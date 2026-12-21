package com.cosbeats.music.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Unified icon registry for CosBeats across phone, shared player UI, Android TV,
 * and desktop, backed by Solar Icons (480 Design, CC BY 4.0) via [SolarVectors].
 */
object CosBeatsIcons {

    // ---- Navigation & Bottom Tabs ----
    val Home: ImageVector get() = SolarVectors.HomeBold
    val HomeUnselected: ImageVector get() = SolarVectors.HomeLinear
    val TabExplore: ImageVector get() = SolarVectors.CompassBold
    val TabExploreUnselected: ImageVector get() = SolarVectors.CompassLinear
    val TabLibrary: ImageVector get() = SolarVectors.MusicLibraryBold
    val TabLibraryUnselected: ImageVector get() = SolarVectors.MusicLibraryLinear
    val TabSearch: ImageVector get() = SolarVectors.SearchActiveRing
    val TabSearchUnselected: ImageVector get() = SolarVectors.SearchLinear
    val Explore: ImageVector get() = SolarVectors.CompassLinear
    val Library: ImageVector get() = SolarVectors.MusicLibraryLinear
    val BooksFill: ImageVector get() = SolarVectors.MusicLibraryBold
    val Search: ImageVector get() = SolarVectors.SearchLinear

    // ---- Transport & Player Controls ----
    val Play: ImageVector get() = SolarVectors.PlayBold
    val Pause: ImageVector get() = SolarVectors.PauseBold
    val SkipNext: ImageVector get() = SolarVectors.SkipNextBold
    val SkipPrevious: ImageVector get() = SolarVectors.SkipPreviousBold
    val FastForward: ImageVector get() = SolarVectors.FastForwardBold
    val FastRewind: ImageVector get() = SolarVectors.FastRewindBold
    val Shuffle: ImageVector get() = SolarVectors.ShuffleLinear
    val Repeat: ImageVector get() = SolarVectors.RepeatLinear
    val RepeatOnce: ImageVector get() = SolarVectors.RepeatOnceLinear
    val Infinity: ImageVector get() = SolarVectors.InfinityLinear
    val Queue: ImageVector get() = SolarVectors.PlaylistLinear
    val QueueMusic: ImageVector get() = SolarVectors.Playlist2Linear
    val LyricsQuote: ImageVector get() = SolarVectors.ChatRoundLineLinear
    val Lyrics: ImageVector get() = SolarVectors.ChatRoundLineLinear
    val Instrumental: ImageVector get() = SolarVectors.MusicNotesBold

    // ---- Favorites & Rating ----
    val Heart: ImageVector get() = SolarVectors.HeartLinear
    val HeartFill: ImageVector get() = SolarVectors.HeartBold
    val Star: ImageVector get() = SolarVectors.StarLinear
    val StarFill: ImageVector get() = SolarVectors.StarBold

    // ---- Audio & Output Devices ----
    val GraphicEq: ImageVector get() = SolarVectors.SoundwaveLinear
    val SurroundSound: ImageVector get() = SolarVectors.SpeakerLinear
    val Speaker: ImageVector get() = SolarVectors.SpeakerLinear
    val VolumeUp: ImageVector get() = SolarVectors.VolumeLoudLinear
    val VolumeDown: ImageVector get() = SolarVectors.VolumeSmallLinear
    val VolumeMute: ImageVector get() = SolarVectors.VolumeLinear
    val VolumeOff: ImageVector get() = SolarVectors.VolumeCrossLinear
    val Headphones: ImageVector get() = SolarVectors.HeadphonesRoundLinear
    val Bluetooth: ImageVector get() = SolarVectors.BluetoothLinear
    val Usb: ImageVector get() = SolarVectors.UsbLinear
    val Plug: ImageVector get() = SolarVectors.PlugCircleLinear
    val Cast: ImageVector get() = SolarVectors.ScreencastLinear
    val CastConnected: ImageVector get() = SolarVectors.ScreencastBold
    val Tv: ImageVector get() = SolarVectors.TvLinear
    val Phone: ImageVector get() = SolarVectors.SmartphoneLinear
    val Car: ImageVector get() = SolarVectors.WheelAngleLinear
    val Equalizer: ImageVector get() = SolarVectors.SoundwaveHorizontalLinear
    val Earbuds: ImageVector get() = SolarVectors.AirbudsLinear

    // ---- Settings & Navigation Actions ----
    val Add: ImageVector get() = SolarVectors.InlineAdd
    val Animation: ImageVector get() = SolarVectors.RunningLinear
    val Appearance: ImageVector get() = SolarVectors.PaletteLinear
    val Apps: ImageVector get() = SolarVectors.Widget2Linear
    val ArrowBack: ImageVector get() = SolarVectors.AltArrowLeftLinear
    val ArrowDown: ImageVector get() = SolarVectors.ArrowDownLinear
    val ArrowForward: ImageVector get() = SolarVectors.ArrowRightLinear
    val ArrowLeft: ImageVector get() = SolarVectors.ArrowLeftLinear
    val ArrowUp: ImageVector get() = SolarVectors.ArrowUpLinear
    val NorthWest: ImageVector get() = SolarVectors.ArrowLeftUpLinear
    val AutoAwesome: ImageVector get() = SolarVectors.StarsLinear
    val SparkleFill: ImageVector get() = SolarVectors.StarsBold
    val BarChart: ImageVector get() = SolarVectors.ChartLinear
    val BlurOff: ImageVector get() = SolarVectors.WaterdropLinear
    val BlurOn: ImageVector get() = SolarVectors.RadialBlurLinear
    val Brightness: ImageVector get() = SolarVectors.Sun2Linear
    val Cached: ImageVector get() = SolarVectors.RefreshLinear
    val Check: ImageVector get() = SolarVectors.InlineCheck
    val CheckCircle: ImageVector get() = SolarVectors.CheckCircleBold
    val ChevronRight: ImageVector get() = SolarVectors.AltArrowRightLinear
    val Clock: ImageVector get() = SolarVectors.ClockCircleLinear
    val Cloud: ImageVector get() = SolarVectors.CloudLinear
    val CloudDone: ImageVector get() = SolarVectors.CloudCheckLinear
    val CloudOff: ImageVector get() = SolarVectors.CloudCrossLinear
    val ContentCopy: ImageVector get() = SolarVectors.CopyLinear
    val DeleteSweep: ImageVector get() = SolarVectors.TrashBinLinear
    val Dns: ImageVector get() = SolarVectors.Server2Linear
    val Download: ImageVector get() = SolarVectors.CloudDownloadLinear
    val DownloadSimple: ImageVector get() = SolarVectors.DownloadMinimalLinear
    val DragHandle: ImageVector get() = SolarVectors.HamburgerMenuLinear
    val Draw: ImageVector get() = SolarVectors.PenNewRoundLinear
    val ErrorOutline: ImageVector get() = SolarVectors.DangerCircleLinear
    val Extension: ImageVector get() = SolarVectors.WidgetAddLinear
    val File: ImageVector get() = SolarVectors.DocumentTextLinear
    val FileDownload: ImageVector get() = SolarVectors.FileDownloadLinear
    val FileDownloadOff: ImageVector get() = SolarVectors.CloudCrossLinear
    val FileUpload: ImageVector get() = SolarVectors.FileSendLinear
    val FilterAlt: ImageVector get() = SolarVectors.FilterLinear
    val Folder: ImageVector get() = SolarVectors.Folder2Linear
    val Font: ImageVector get() = SolarVectors.TextLinear
    val FrameRate: ImageVector get() = SolarVectors.StopwatchLinear
    val Fullscreen: ImageVector get() = SolarVectors.MaximizeSquare2Linear
    val FullscreenExit: ImageVector get() = SolarVectors.MinimizeSquare2Linear
    val Gradient: ImageVector get() = SolarVectors.FiltersLinear
    val GridView: ImageVector get() = SolarVectors.Widget2Linear
    val Groups: ImageVector get() = SolarVectors.UsersGroupLinear
    val History: ImageVector get() = SolarVectors.HistoryLinear
    val Key: ImageVector get() = SolarVectors.KeyLinear
    val Label: ImageVector get() = SolarVectors.TagLinear
    val Language: ImageVector get() = SolarVectors.GlobalLinear
    val LibraryMusic: ImageVector get() = SolarVectors.MusicNotesLinear
    val Link: ImageVector get() = SolarVectors.LinkLinear
    val ListView: ImageVector get() = SolarVectors.ListLinear
    val LocalOffer: ImageVector get() = SolarVectors.TagLinear
    val Lock: ImageVector get() = SolarVectors.LockKeyholeLinear
    val LockOpen: ImageVector get() = SolarVectors.LockKeyholeUnlockedLinear
    val Memory: ImageVector get() = SolarVectors.CpuLinear
    val Miscellaneous: ImageVector get() = SolarVectors.MenuDotsCircleLinear
    val MoreHoriz: ImageVector get() = SolarVectors.MenuDotsLinear
    val MoreVert: ImageVector get() = SolarVectors.MenuDotsVertLinear
    val MotionPhotosOff: ImageVector get() = SolarVectors.StopCircleLinear
    val MusicNote: ImageVector get() = SolarVectors.MusicNote2Linear
    val MusicOff: ImageVector get() = SolarVectors.VolumeCrossLinear
    val Notes: ImageVector get() = SolarVectors.NotesLinear
    val Performance: ImageVector get() = SolarVectors.SpedometerMaxLinear
    val Person: ImageVector get() = SolarVectors.UserLinear
    val PlayCircle: ImageVector get() = SolarVectors.PlayCircleLinear
    val PlaylistPlay: ImageVector get() = SolarVectors.PlaylistMinimal2Linear
    val RadioButtonChecked: ImageVector get() = SolarVectors.RecordCircleBold
    val RadioButtonUnchecked: ImageVector get() = SolarVectors.RecordLinear
    val Refresh: ImageVector get() = SolarVectors.RefreshLinear
    val Preferences: ImageVector get() = SolarVectors.ToggleSwitchesLinear
    val Settings: ImageVector get() = SolarVectors.SettingsLinear
    val Share: ImageVector get() = SolarVectors.ShareLinear
    val ShowChart: ImageVector get() = SolarVectors.GraphUpLinear
    val SignalCellularAlt: ImageVector get() = SolarVectors.Chart2Linear
    val SmartButton: ImageVector get() = SolarVectors.CursorLinear
    val Sort: ImageVector get() = SolarVectors.SortFromTopLinear
    val Storage: ImageVector get() = SolarVectors.SsdSquareLinear
    val Translate: ImageVector get() = SolarVectors.Dialog2Linear
    val Tune: ImageVector get() = SolarVectors.Tuning2Linear
    val VisibilityOff: ImageVector get() = SolarVectors.EyeClosedLinear
    val Warning: ImageVector get() = SolarVectors.DangerTriangleLinear
    val Waves: ImageVector get() = SolarVectors.SoundwaveLinear
    val WebAssetOff: ImageVector get() = SolarVectors.SlashCircleLinear
    val Wifi: ImageVector get() = SolarVectors.HomeWifiAngleLinear
    val YourData: ImageVector get() = SolarVectors.ArchiveLinear

    // ---- Menus & Track Actions ----
    val AddToPlaylist: ImageVector get() = SolarVectors.AddFolderLinear
    val Album: ImageVector get() = SolarVectors.VinylRecordLinear
    val Artist: ImageVector get() = SolarVectors.Microphone2Linear
    val Bug: ImageVector get() = SolarVectors.BugLinear
    val Close: ImageVector get() = SolarVectors.InlineClose
    val Downloaded: ImageVector get() = SolarVectors.CheckCircleLinear
    val Info: ImageVector get() = SolarVectors.InfoCircleLinear
    val Open: ImageVector get() = SolarVectors.AltArrowRightLinear
    val Pencil: ImageVector get() = SolarVectors.Pen2Linear
    val Pin: ImageVector get() = SolarVectors.PinLinear
    val PlayLast: ImageVector get() = SolarVectors.ListDownMinimalLinear
    val PlayNext: ImageVector get() = SolarVectors.ListUpMinimalLinear
    val Radio: ImageVector get() = SolarVectors.RadioLinear
    val RemoveFromPlaylist: ImageVector get() = SolarVectors.ListCrossMinimalLinear
    val Reorder: ImageVector get() = SolarVectors.SortVerticalLinear
    val Revert: ImageVector get() = SolarVectors.UndoLeftRoundLinear
    val Undo: ImageVector get() = SolarVectors.UndoLeftRoundLinear
    val SleepTimer: ImageVector get() = SolarVectors.MoonStarsLinear
    val Sliders: ImageVector get() = SolarVectors.Tuning2Linear
    val Trash: ImageVector get() = SolarVectors.TrashBinLinear
    val Upgrade: ImageVector get() = SolarVectors.StarsLinear
    val Upload: ImageVector get() = SolarVectors.UploadLinear
    val UploadSimple: ImageVector get() = SolarVectors.UploadLinear
    val Video: ImageVector get() = SolarVectors.VideocameraRecordLinear

    // ---- Onboarding / Mood Icons ----
    val Bolt: ImageVector get() = SolarVectors.BoltLinear
    val Fitness: ImageVector get() = SolarVectors.DumbbellLargeLinear
    val Spa: ImageVector get() = SolarVectors.MeditationRoundLinear
    val Brain: ImageVector get() = SolarVectors.AtomLinear
    val Smile: ImageVector get() = SolarVectors.SmileCircleLinear
}
