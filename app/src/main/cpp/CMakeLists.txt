cmake_minimum_required(VERSION 3.22.1)
project(cosbeats_native LANGUAGES C CXX)

get_filename_component(COSBEATS_NATIVE_DIR
    "${CMAKE_CURRENT_SOURCE_DIR}/../../../../native"
    ABSOLUTE)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Automix's loop mix: two Signalsmith Stretch decks looping whole bars on a
# ramping tempo, rendered inside the outgoing player's audio sink. Signalsmith
# Stretch and its FFT (signalsmith-linear) are MIT and header-only, vendored
# under native/third_party. Fast-math is safe here (nothing in it depends on
# exact IEEE behaviour) and lets the STFT's complex arithmetic vectorise.
add_library(cosbeats_loopmix SHARED
    ${COSBEATS_NATIVE_DIR}/loopmix/loop_mix_renderer.cpp
    jni/loopmix_jni.cpp
)
target_include_directories(cosbeats_loopmix PRIVATE
    ${COSBEATS_NATIVE_DIR}
    ${COSBEATS_NATIVE_DIR}/third_party
)
target_compile_options(cosbeats_loopmix PRIVATE -O3 -ffast-math -fvisibility=hidden -Wno-unused-parameter)
target_link_options(cosbeats_loopmix PRIVATE "-Wl,-z,max-page-size=16384")

# DSD playback (DSF/DFF). The decimator turns 1-bit DSD into float PCM for
# DsdExtractor; DST is the lossless compression SACD rips use inside DFF.
# DST is LGPL (see dsd/dst/NOTICE.md), so it is a library of its own that can
# be rebuilt or swapped without touching the rest.
add_library(cosbeats_dsd SHARED dsd/dsd_decimator.cpp)
target_compile_options(cosbeats_dsd PRIVATE -O3 -fno-fast-math -ffp-contract=off -fvisibility=hidden)
target_link_options(cosbeats_dsd PRIVATE "-Wl,-z,max-page-size=16384")

add_library(cosbeats_dst SHARED dsd/dst/decoder.c dsd/dst/jni.cpp)
target_compile_options(cosbeats_dst PRIVATE -O3 -fno-strict-aliasing -fvisibility=hidden)
target_link_options(cosbeats_dst PRIVATE "-Wl,-z,max-page-size=16384")

# Bit-perfect output (see playback/audio/bitperfect). AAudio exclusive streams
# through Oboe, built from a pinned release with its format/rate conversion
# compiled out: a stream that needed converting is one this library rejects.
# Oboe is Apache-2.0; exclusive_output.cpp is adapted from Mornye (LGPL-3.0).
include(FetchContent)
set(OBOE_DISABLE_CONVERSION ON CACHE BOOL "" FORCE)
FetchContent_Declare(oboe
    URL https://github.com/google/oboe/archive/refs/tags/1.11.0.tar.gz
    URL_HASH SHA256=0ccf2110640a2b4489f1c93a404f2978656b434d8c5dc9cb6258f9cc95c79b15)
FetchContent_MakeAvailable(oboe)

add_library(cosbeats_exclusive SHARED bitperfect/exclusive_output.cpp)
target_compile_options(cosbeats_exclusive PRIVATE -Os -Wall -Wextra -fvisibility=hidden)
target_link_libraries(cosbeats_exclusive PRIVATE oboe ${log-lib})
# Only JNI is public: Oboe is static, and its symbols must not keep otherwise
# unused code alive or be exported from this library.
target_link_options(cosbeats_exclusive PRIVATE
    "-Wl,-z,max-page-size=16384"
    "-Wl,--gc-sections"
    "-Wl,--version-script,${CMAKE_CURRENT_SOURCE_DIR}/bitperfect/exports.map")
set_property(TARGET cosbeats_exclusive APPEND PROPERTY LINK_DEPENDS
    "${CMAKE_CURRENT_SOURCE_DIR}/bitperfect/exports.map")

# Direct USB output: a userspace USB Audio Class driver on libusb, so a DAC
# can be streamed to without Android's mixer on any Android version. libusb
# (LGPL-2.1) is built from its pinned release using the source list and
# config.h it ships for Android (android/jni/libusb.mk). The transport is
# adapted from Mornye's Rust driver (LGPL-3.0).
FetchContent_Declare(libusb
    URL https://github.com/libusb/libusb/releases/download/v1.0.27/libusb-1.0.27.tar.bz2
    URL_HASH SHA256=ffaa41d741a8a3bee244ac8e54a72ea05bf2879663c098c82fc5757853441575)
FetchContent_MakeAvailable(libusb)
add_library(cosbeats_libusb STATIC
    ${libusb_SOURCE_DIR}/libusb/core.c
    ${libusb_SOURCE_DIR}/libusb/descriptor.c
    ${libusb_SOURCE_DIR}/libusb/hotplug.c
    ${libusb_SOURCE_DIR}/libusb/io.c
    ${libusb_SOURCE_DIR}/libusb/sync.c
    ${libusb_SOURCE_DIR}/libusb/strerror.c
    ${libusb_SOURCE_DIR}/libusb/os/linux_usbfs.c
    ${libusb_SOURCE_DIR}/libusb/os/events_posix.c
    ${libusb_SOURCE_DIR}/libusb/os/threads_posix.c
    ${libusb_SOURCE_DIR}/libusb/os/linux_netlink.c)
target_include_directories(cosbeats_libusb
    PRIVATE ${libusb_SOURCE_DIR}/android ${libusb_SOURCE_DIR}/libusb/os
    PUBLIC ${libusb_SOURCE_DIR}/libusb)
target_compile_options(cosbeats_libusb PRIVATE -Os -fvisibility=hidden -pthread -w)
set_target_properties(cosbeats_libusb PROPERTIES POSITION_INDEPENDENT_CODE ON)

add_library(cosbeats_usb SHARED bitperfect/usb_transport.cpp)
target_compile_options(cosbeats_usb PRIVATE -Os -Wall -Wextra -fvisibility=hidden)
target_link_libraries(cosbeats_usb PRIVATE cosbeats_libusb log)
target_link_options(cosbeats_usb PRIVATE
    "-Wl,-z,max-page-size=16384"
    "-Wl,--gc-sections"
    "-Wl,--version-script,${CMAKE_CURRENT_SOURCE_DIR}/bitperfect/exports.map")
set_property(TARGET cosbeats_usb APPEND PROPERTY LINK_DEPENDS
    "${CMAKE_CURRENT_SOURCE_DIR}/bitperfect/exports.map")
