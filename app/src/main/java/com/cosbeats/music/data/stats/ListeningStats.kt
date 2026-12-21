package com.cosbeats.music.data.stats

import android.content.Context
import android.util.Log
import androidx.room.Room
import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.stats.db.ListeningDatabase
import com.cosbeats.music.data.stats.db.PlaybackDao
import com.cosbeats.music.data.stats.db.PlaybackEvent
import com.cosbeats.music.data.stats.db.TrackStat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object ListeningStats {

    private const val TAG = "CosBeatsListening"
    private const val DIRECTORY = "listening"

    private lateinit var db: ListeningDatabase
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()
    
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun init(context: Context) {
        db = Room.databaseBuilder(
            context.applicationContext,
            ListeningDatabase::class.java, "listening_stats.db"
        ).fallbackToDestructiveMigration().build()

        scope.launch {
            migrateLegacyJson(context)
        }
    }

    fun record(song: Song, playedMs: Long, countsAsPlay: Boolean, timestamp: Long = System.currentTimeMillis()) {
        if (!this::db.isInitialized) return
        if (playedMs <= 0 && !countsAsPlay) return
        if (song.videoId.isBlank()) return
        
        val now = timestamp
        
        val primaryArtistName = primaryArtist(song.artist) ?: song.artist
        ArtistFacts.noticed(primaryArtistName)
        
        val event = PlaybackEvent(
            timestamp = now,
            videoId = song.videoId,
            title = song.title,
            artist = primaryArtistName,
            albumName = song.albumName?.trim()?.takeIf { it.isNotEmpty() },
            albumId = song.albumId,
            artistId = song.artistId,
            thumbnailUrl = song.thumbnailUrl,
            durationMs = playedMs,
            plays = if (countsAsPlay) 1 else 0
        )
        
        scope.launch {
            try {
                db.playbackDao().insert(event)
                _revision.value += 1
            } catch (e: Exception) {
                Log.e(TAG, "Failed to record playback event", e)
            }
        }
    }

    fun flush() {
        // No-op for Room database. It handles its own flushing.
    }

    suspend fun summary(period: ReplayPeriod): ReplaySummary = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        if (!this@ListeningStats::db.isInitialized) {
            return@withContext emptySummary(period, today)
        }
        try {
            val endMs = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            
            val startMs = when (period) {
                ReplayPeriod.TODAY -> today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                ReplayPeriod.THIS_WEEK -> today.minusDays(6).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                ReplayPeriod.THIS_MONTH -> YearMonth.from(today).atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                ReplayPeriod.THIS_YEAR -> YearMonth.from(today).withMonth(1).atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                ReplayPeriod.ALL_TIME -> 0L
            }

            val dao = db.playbackDao()
            val totalMs = dao.getTotalMs(startMs, endMs) ?: 0L
            val totalPlays = dao.getTotalPlays(startMs, endMs) ?: 0
            
            val topTracks = dao.getTopTracks(startMs, endMs).map {
                RankedSong(
                    song = Song(
                        videoId = it.videoId ?: "",
                        title = it.title ?: "",
                        artist = it.artist ?: "",
                        thumbnailUrl = it.thumbnailUrl,
                        artistId = it.artistId,
                        albumId = it.albumId,
                        albumName = it.albumName
                    ),
                    ms = it.totalMs,
                    plays = it.totalPlays
                )
            }
            
            val topArtists = dao.getTopArtists(startMs, endMs).map {
                val artistTitle = it.artist ?: "Unknown Artist"
                RankedEntry(
                    title = artistTitle,
                    subtitle = null,
                    artworkUrl = ArtistFacts.imageFor(artistTitle) ?: it.thumbnailUrl,
                    browseId = it.artistId ?: ArtistFacts.browseIdFor(artistTitle),
                    ms = it.totalMs,
                    plays = it.totalPlays
                )
            }
            
            val topAlbums = dao.getTopAlbums(startMs, endMs).map {
                RankedEntry(
                    title = it.albumName ?: "Unknown Album",
                    subtitle = it.artist,
                    artworkUrl = it.thumbnailUrl,
                    browseId = it.albumId,
                    ms = it.totalMs,
                    plays = it.totalPlays
                )
            }
        
            topArtists.take(15).filter { it.artworkUrl == null || it.browseId == null }
                .forEach { ArtistFacts.noticed(it.title) }

            val events = dao.getEventsInRange(startMs, endMs)
            val hours = LongArray(24)
            val daySums = HashMap<String, Long>()
            val df = DateTimeFormatter.ofPattern("yyyy-MM-dd")
            
            events.forEach { ev ->
                val at = Instant.ofEpochMilli(ev.timestamp).atZone(ZoneId.systemDefault())
                hours[at.hour] += ev.durationMs
                val dayKey = at.format(df)
                daySums[dayKey] = (daySums[dayKey] ?: 0L) + ev.durationMs
            }
            
            val busiest = daySums.entries.maxByOrNull { it.value }
            
            val earliestMs = dao.getEarliestTimestamp()
            val since = earliestMs?.let {
                YearMonth.from(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())).toString()
            }

            val distinctArtistsCount = dao.getDistinctArtistsCount(startMs, endMs)
            val diversity = if (totalPlays > 0) distinctArtistsCount.toFloat() / totalPlays else 0f

            val finishedCount = events.count { it.plays > 0 }
            
            var longestStreak = 0
            val topStreakArtist = topArtists.firstOrNull()?.title
            if (topStreakArtist != null) {
                val artistDays = events.filter { it.artist.equals(topStreakArtist, ignoreCase = true) }
                    .map { Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault()).toLocalDate() }
                    .distinct()
                    .sorted()
                
                var currentStreak = 0
                var maxStreak = 0
                var prevDate: LocalDate? = null
                for (date in artistDays) {
                    if (prevDate == null || prevDate.plusDays(1) == date) {
                        currentStreak++
                    } else {
                        currentStreak = 1
                    }
                    if (currentStreak > maxStreak) maxStreak = currentStreak
                    prevDate = date
                }
                longestStreak = maxStreak
            }

            val peakH = hours.withIndex().filter { it.value > 0 }.maxByOrNull { it.value }?.index
            val primeTimeHour = peakH?.let { h ->
                val amPm = if (h < 12) "AM" else "PM"
                val displayH = when (h) {
                    0 -> 12
                    in 1..12 -> h
                    else -> h - 12
                }
                "$displayH $amPm"
            }
            val primeTimeCat = peakH?.let { h ->
                when (h) {
                    in 0..4, in 22..23 -> "Night Owl"
                    in 5..11 -> "Morning Ritual"
                    in 12..17 -> "Afternoon Flow"
                    else -> "Evening Groove"
                }
            }

            val topSong = topTracks.firstOrNull()
            val heavyRotTitle = topSong?.song?.title
            val heavyRotArtist = topSong?.song?.artist
            val heavyRotPlays = topSong?.plays ?: 0

            val earliestTracks = dao.getEarliestTracks(15).map { it.toRankedSong() }
            val cutoff14Days = System.currentTimeMillis() - (14L * 24 * 60 * 60 * 1000L)
            val forgottenGems = dao.getForgottenGems(cutoff14Days, 2, 15).map { it.toRankedSong() }

            val activityGrid = computeActivityGrid(period, today, events, hours, daySums, dao)

            ReplaySummary(
                period = period,
                label = period.label(today),
                totalMs = totalMs,
                totalPlays = totalPlays,
                songs = topTracks,
                artists = topArtists,
                albums = topAlbums,
                hourOfDay = hours.toList(),
                busiestDay = busiest?.key,
                busiestDayMs = busiest?.value ?: 0L,
                distinctSongs = dao.getDistinctTracksCount(startMs, endMs),
                distinctArtists = distinctArtistsCount,
                distinctAlbums = dao.getDistinctAlbumsCount(startMs, endMs),
                since = since,
                trendBars = computeTrendBars(period, today, dao),
                diversityScore = diversity,
                longestStreakDays = longestStreak,
                topStreakArtist = topStreakArtist,
                finishedCount = finishedCount,
                totalEventCount = events.size,
                heatmapData = daySums,
                activityGrid = activityGrid,
                primeTimeHourText = primeTimeHour,
                primeTimeCategory = primeTimeCat,
                heavyRotationTitle = heavyRotTitle,
                heavyRotationArtist = heavyRotArtist,
                heavyRotationPlays = heavyRotPlays,
                earliestTracks = earliestTracks,
                forgottenGems = forgottenGems,
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to compute replay summary for $period", t)
            emptySummary(period, today)
        }
    }

    private fun emptySummary(period: ReplayPeriod, today: LocalDate): ReplaySummary {
        val emptyGrid = PeriodActivityGrid(
            period = period,
            title = when (period) {
                ReplayPeriod.TODAY -> "24-HOUR RHYTHM"
                ReplayPeriod.THIS_WEEK -> "7-DAY ACTIVITY"
                ReplayPeriod.THIS_MONTH -> "MONTHLY CALENDAR"
                ReplayPeriod.THIS_YEAR -> "12-MONTH OVERVIEW"
                ReplayPeriod.ALL_TIME -> "YEARLY HISTORY"
            },
            subtitle = period.label(today),
            cells = emptyList(),
            columns = if (period == ReplayPeriod.TODAY) 12 else 7,
            maxMs = 1L,
            totalMs = 0L,
        )
        return ReplaySummary(
            period = period,
            label = period.label(today),
            totalMs = 0L,
            totalPlays = 0,
            songs = emptyList(),
            artists = emptyList(),
            albums = emptyList(),
            hourOfDay = List(24) { 0L },
            busiestDay = null,
            busiestDayMs = 0L,
            distinctSongs = 0,
            distinctArtists = 0,
            distinctAlbums = 0,
            since = null,
            trendBars = emptyList(),
            activityGrid = emptyGrid,
        )
    }

    suspend fun months(): List<YearMonth> = withContext(Dispatchers.IO) {
        if (!this@ListeningStats::db.isInitialized) return@withContext emptyList()
        try {
            val earliest = db.playbackDao().getEarliestTimestamp() ?: return@withContext emptyList()
            val current = YearMonth.now()
            var ym = YearMonth.from(Instant.ofEpochMilli(earliest).atZone(ZoneId.systemDefault()))
            val list = mutableListOf<YearMonth>()
            while (!ym.isAfter(current)) {
                list.add(ym)
                ym = ym.plusMonths(1)
            }
            list
        } catch (_: Throwable) {
            emptyList()
        }
    }

    suspend fun getAllPlayedVideoIds(): Set<String> = withContext(Dispatchers.IO) {
        if (!this@ListeningStats::db.isInitialized) return@withContext emptySet()
        try {
            db.playbackDao().getAllPlayedVideoIds().filter { it.isNotBlank() }.toSet()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get all played video ids", e)
            emptySet()
        }
    }

    suspend fun getPlayedVideoIdsForArtist(artist: String): Set<String> = withContext(Dispatchers.IO) {
        if (!this@ListeningStats::db.isInitialized) return@withContext emptySet()
        try {
            db.playbackDao().getPlayedVideoIdsForArtist(artist).filter { it.isNotBlank() }.toSet()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get played video ids for artist $artist", e)
            emptySet()
        }
    }

    suspend fun getEarliestTracks(limit: Int = 20): List<RankedSong> = withContext(Dispatchers.IO) {
        if (!this@ListeningStats::db.isInitialized) return@withContext emptyList()
        try {
            db.playbackDao().getEarliestTracks(limit).map { it.toRankedSong() }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get earliest tracks", e)
            emptyList()
        }
    }

    suspend fun getForgottenGems(cutoffDaysAgo: Long = 14, minPlays: Int = 2, limit: Int = 20): List<RankedSong> = withContext(Dispatchers.IO) {
        if (!this@ListeningStats::db.isInitialized) return@withContext emptyList()
        try {
            val cutoffTime = System.currentTimeMillis() - (cutoffDaysAgo * 24 * 60 * 60 * 1000L)
            db.playbackDao().getForgottenGems(cutoffTime, minPlays, limit).map { it.toRankedSong() }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get forgotten gems", e)
            emptyList()
        }
    }

    private fun computeActivityGrid(
        period: ReplayPeriod,
        today: LocalDate,
        events: List<PlaybackEvent>,
        hours: LongArray,
        daySums: Map<String, Long>,
        dao: PlaybackDao,
    ): PeriodActivityGrid {
        val df = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        val zone = ZoneId.systemDefault()

        return when (period) {
            ReplayPeriod.TODAY -> {
                val currentHour = Instant.now().atZone(zone).hour
                val totalTodayMs = hours.sum()
                // 6 sections of 4 hours each: 00..03, 04..07, 08..11, 12..15, 16..19, 20..23
                val sectionSums = (0 until 6).map { sec ->
                    val hRange = (sec * 4) until ((sec + 1) * 4)
                    hRange.sumOf { hours.getOrElse(it) { 0L } }
                }
                val maxSectionMs = sectionSums.maxOrNull()?.coerceAtLeast(1L) ?: 1L
                val sectionLabels = listOf("00-04", "04-08", "08-12", "12-16", "16-20", "20-24")
                val sectionSublabels = listOf(
                    "12:00 AM – 4:00 AM · Late Night",
                    "4:00 AM – 8:00 AM · Early Morning",
                    "8:00 AM – 12:00 PM · Morning",
                    "12:00 PM – 4:00 PM · Afternoon",
                    "4:00 PM – 8:00 PM · Evening",
                    "8:00 PM – 12:00 AM · Night",
                )

                val cells = (0 until 6).map { sec ->
                    val ms = sectionSums[sec]
                    val intensity = (ms.toFloat() / maxSectionMs).coerceIn(0f, 1f)
                    val isCurrent = currentHour in (sec * 4 until (sec + 1) * 4)
                    ActivityCell(
                        id = "sec_$sec",
                        label = sectionLabels[sec],
                        sublabel = sectionSublabels[sec],
                        ms = ms,
                        intensity = intensity,
                        isCurrent = isCurrent,
                    )
                }

                PeriodActivityGrid(
                    period = period,
                    title = "DAILY RHYTHM",
                    subtitle = "Today · 6 blocks (4 hrs each)",
                    cells = cells,
                    columns = 6,
                    maxMs = maxSectionMs,
                    totalMs = totalTodayMs,
                )
            }

            ReplayPeriod.THIS_WEEK -> {
                val weekDates = (6 downTo 0).map { today.minusDays(it.toLong()) }
                val weekMsList = weekDates.map { date -> daySums[date.format(df)] ?: 0L }
                val maxDayMs = weekMsList.maxOrNull()?.coerceAtLeast(1L) ?: 1L
                val totalWeekMs = weekMsList.sum()
                val dayShortNames = listOf("M", "T", "W", "T", "F", "S", "S")
                val cells = weekDates.mapIndexed { idx, date ->
                    val ms = weekMsList[idx]
                    val intensity = (ms.toFloat() / maxDayMs).coerceIn(0f, 1f)
                    val label = dayShortNames[(date.dayOfWeek.value - 1).coerceIn(0, 6)]
                    val sublabel = date.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()))
                    ActivityCell(
                        id = "w_${date.format(df)}",
                        label = label,
                        sublabel = sublabel,
                        ms = ms,
                        intensity = intensity,
                        isCurrent = (date == today),
                    )
                }
                PeriodActivityGrid(
                    period = period,
                    title = "7-DAY ACTIVITY",
                    subtitle = "Past 7 days",
                    cells = cells,
                    columns = 7,
                    maxMs = maxDayMs,
                    totalMs = totalWeekMs,
                )
            }

            ReplayPeriod.THIS_MONTH -> {
                val ym = YearMonth.from(today)
                val daysInMonth = ym.lengthOfMonth()
                val firstDay = ym.atDay(1)
                val firstDayOfWeek = firstDay.dayOfWeek.value // 1 = Monday, 7 = Sunday
                val fillerCountBefore = firstDayOfWeek - 1

                val monthDays = (1..daysInMonth).map { ym.atDay(it) }
                val dayMsList = monthDays.map { date -> daySums[date.format(df)] ?: 0L }
                val maxDayMs = dayMsList.maxOrNull()?.coerceAtLeast(1L) ?: 1L
                val totalMonthMs = dayMsList.sum()

                val cells = mutableListOf<ActivityCell>()
                for (i in 0 until fillerCountBefore) {
                    cells.add(
                        ActivityCell(
                            id = "filler_pre_$i",
                            label = "",
                            sublabel = "",
                            ms = 0L,
                            intensity = 0f,
                            isFiller = true,
                        ),
                    )
                }
                monthDays.forEachIndexed { idx, date ->
                    val ms = dayMsList[idx]
                    val intensity = (ms.toFloat() / maxDayMs).coerceIn(0f, 1f)
                    val sublabel = date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault()))
                    cells.add(
                        ActivityCell(
                            id = "m_${date.format(df)}",
                            label = (idx + 1).toString(),
                            sublabel = sublabel,
                            ms = ms,
                            intensity = intensity,
                            isCurrent = (date == today),
                        ),
                    )
                }
                val remainder = cells.size % 7
                if (remainder != 0) {
                    val fillerCountAfter = 7 - remainder
                    for (i in 0 until fillerCountAfter) {
                        cells.add(
                            ActivityCell(
                                id = "filler_post_$i",
                                label = "",
                                sublabel = "",
                                ms = 0L,
                                intensity = 0f,
                                isFiller = true,
                            ),
                        )
                    }
                }
                val monthName = ym.month.name.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase(Locale.ROOT) }
                PeriodActivityGrid(
                    period = period,
                    title = "MONTHLY CALENDAR",
                    subtitle = "$monthName ${today.year} · $daysInMonth days",
                    cells = cells,
                    columns = 7,
                    maxMs = maxDayMs,
                    totalMs = totalMonthMs,
                )
            }

            ReplayPeriod.THIS_YEAR -> {
                val currentYm = YearMonth.from(today)
                val monthSums = LongArray(12)
                events.forEach { ev ->
                    val at = Instant.ofEpochMilli(ev.timestamp).atZone(zone)
                    if (at.year == today.year && at.monthValue in 1..12) {
                        monthSums[at.monthValue - 1] += ev.durationMs
                    }
                }
                val maxMonthMs = monthSums.maxOrNull()?.coerceAtLeast(1L) ?: 1L
                val totalYearMs = monthSums.sum()
                val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

                val cells = (1..12).map { m ->
                    val ms = monthSums[m - 1]
                    val intensity = (ms.toFloat() / maxMonthMs).coerceIn(0f, 1f)
                    val ym = YearMonth.of(today.year, m)
                    val sublabel = ym.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
                    ActivityCell(
                        id = "yr_${today.year}_$m",
                        label = monthNames[m - 1],
                        sublabel = sublabel,
                        ms = ms,
                        intensity = intensity,
                        isCurrent = (ym == currentYm),
                    )
                }
                PeriodActivityGrid(
                    period = period,
                    title = "12-MONTH OVERVIEW",
                    subtitle = "${today.year} · All months",
                    cells = cells,
                    columns = 6,
                    maxMs = maxMonthMs,
                    totalMs = totalYearMs,
                )
            }

            ReplayPeriod.ALL_TIME -> {
                val earliestTimestamp = dao.getEarliestTimestamp()
                val earliestYear = if (earliestTimestamp != null && earliestTimestamp > 0) {
                    Instant.ofEpochMilli(earliestTimestamp).atZone(zone).year
                } else {
                    today.year - 4
                }
                val minStartYear = (today.year - 7).coerceAtLeast(2015)
                val startYear = earliestYear.coerceIn(minStartYear, today.year - 4)
                val years = (startYear..today.year).toList()

                val yearSums = HashMap<Int, Long>()
                events.forEach { ev ->
                    val at = Instant.ofEpochMilli(ev.timestamp).atZone(zone)
                    yearSums[at.year] = (yearSums[at.year] ?: 0L) + ev.durationMs
                }
                val maxYearMs = years.maxOfOrNull { yearSums[it] ?: 0L }?.coerceAtLeast(1L) ?: 1L
                val totalAllTimeMs = years.sumOf { yearSums[it] ?: 0L }

                val cells = years.map { yr ->
                    val ms = yearSums[yr] ?: 0L
                    val intensity = (ms.toFloat() / maxYearMs).coerceIn(0f, 1f)
                    ActivityCell(
                        id = "all_$yr",
                        label = yr.toString(),
                        sublabel = "Year $yr",
                        ms = ms,
                        intensity = intensity,
                        isCurrent = (yr == today.year),
                    )
                }
                PeriodActivityGrid(
                    period = period,
                    title = "YEARLY HISTORY",
                    subtitle = "$startYear – ${today.year} (${years.size} years)",
                    cells = cells,
                    columns = years.size.coerceAtLeast(4),
                    maxMs = maxYearMs,
                    totalMs = totalAllTimeMs,
                )
            }
        }
    }

    private fun computeTrendBars(period: ReplayPeriod, today: LocalDate, dao: PlaybackDao): List<TrendBar> {
        return when (period) {
            ReplayPeriod.TODAY -> {
                (6 downTo 0).map { offset ->
                    val date = today.minusDays(offset.toLong())
                    val start = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val end = date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val ms = dao.getMsInRange(start, end) ?: 0L
                    TrendBar(label = date.dayOfWeek.name.take(1), ms = ms, isCurrent = (offset == 0))
                }
            }
            ReplayPeriod.THIS_WEEK -> {
                (3 downTo 0).map { weekOffset ->
                    val weekEnd = today.minusDays(weekOffset * 7L)
                    val weekStart = weekEnd.minusDays(6L)
                    val start = weekStart.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val end = weekEnd.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val ms = dao.getMsInRange(start, end) ?: 0L
                    TrendBar(label = if (weekOffset == 0) "Now" else "${weekOffset}w", ms = ms, isCurrent = (weekOffset == 0))
                }
            }
            ReplayPeriod.THIS_MONTH -> {
                val currentYm = YearMonth.from(today)
                (5 downTo 0).map { offset ->
                    val ym = currentYm.minusMonths(offset.toLong())
                    val start = ym.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val end = ym.plusMonths(1).atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val ms = dao.getMsInRange(start, end) ?: 0L
                    TrendBar(label = ym.month.name.take(1), ms = ms, isCurrent = (offset == 0))
                }
            }
            ReplayPeriod.THIS_YEAR, ReplayPeriod.ALL_TIME -> {
                (4 downTo 0).map { offset ->
                    val year = today.year - offset
                    val start = YearMonth.of(year, 1).atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val end = YearMonth.of(year + 1, 1).atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val ms = dao.getMsInRange(start, end) ?: 0L
                    TrendBar(label = (year % 100).toString(), ms = ms, isCurrent = (offset == 0))
                }
            }
        }
    }

    private suspend fun migrateLegacyJson(context: Context) {
        val directory = File(context.filesDir, DIRECTORY)
        if (!directory.exists()) return
        
        val files = directory.listFiles()?.filter { it.name.endsWith(".json") } ?: return
        if (files.isEmpty()) return

        val dao = db.playbackDao()
        for (file in files) {
            try {
                val content = file.readText()
                val bucket = json.decodeFromString(StoredBucket.serializer(), content)
                
                val ym = YearMonth.parse(bucket.month)
                val baseTime = ym.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                
                val events = bucket.tracks.map { track ->
                    PlaybackEvent(
                        timestamp = track.last.takeIf { it > 0 } ?: baseTime,
                        videoId = track.id,
                        title = track.title,
                        artist = track.artist,
                        albumName = track.album,
                        albumId = track.albumId,
                        artistId = track.artistId,
                        thumbnailUrl = track.art,
                        durationMs = track.ms,
                        plays = track.plays
                    )
                }
                
                if (events.isNotEmpty()) {
                    dao.insertAll(events)
                }
                
                file.delete()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to migrate legacy bucket: ${file.name}", e)
            }
        }
    }

    suspend fun exportAll(): List<StoredBucket> {
        val events = db.playbackDao().getEventsInRange(0L, Long.MAX_VALUE)
        val buckets = HashMap<String, StoredBucket>()
        
        for (ev in events) {
            val at = Instant.ofEpochMilli(ev.timestamp).atZone(ZoneId.systemDefault())
            val ym = YearMonth.from(at).toString()
            val bucket = buckets.getOrPut(ym) { StoredBucket(month = ym) }
            
            val tracksMutable = bucket.tracks.toMutableList()
            val existingTrack = tracksMutable.find { it.id == ev.videoId }
            if (existingTrack != null) {
                existingTrack.ms += ev.durationMs
                existingTrack.plays += ev.plays
                if (ev.timestamp > existingTrack.last) existingTrack.last = ev.timestamp
            } else {
                tracksMutable.add(TrackEntry(
                    id = ev.videoId, title = ev.title, artist = ev.artist,
                    album = ev.albumName, albumId = ev.albumId, artistId = ev.artistId,
                    art = ev.thumbnailUrl, ms = ev.durationMs, plays = ev.plays, last = ev.timestamp
                ))
            }
            buckets[ym] = bucket.copy(tracks = tracksMutable)
        }
        
        return buckets.values.toList()
    }

    fun importAll(buckets: List<StoredBucket>) {
        scope.launch {
            db.clearAllTables()
            val dao = db.playbackDao()
            val allEvents = mutableListOf<PlaybackEvent>()
            
            for (bucket in buckets) {
                val ym = YearMonth.parse(bucket.month)
                val baseTime = ym.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                
                for (track in bucket.tracks) {
                    allEvents.add(PlaybackEvent(
                        timestamp = track.last.takeIf { it > 0 } ?: baseTime,
                        videoId = track.id,
                        title = track.title,
                        artist = track.artist,
                        albumName = track.album,
                        albumId = track.albumId,
                        artistId = track.artistId,
                        thumbnailUrl = track.art,
                        durationMs = track.ms,
                        plays = track.plays
                    ))
                }
            }
            
            if (allEvents.isNotEmpty()) {
                dao.insertAll(allEvents)
            }
        }
    }

    private val CREDIT_SEPARATORS = Regex(
        """\s*[,/\\•|;]\s*|\s+&\s+|\s+[xX]\s+|\s+feat\.?\s+|\s+ft\.?\s+|\s+featuring\s+|\s*\([^)]*feat[^)]*\)""",
        RegexOption.IGNORE_CASE,
    )

    fun primaryArtist(credit: String): String? {
        lastCredit?.let { (raw, name) -> if (raw == credit) return name }
        val name = credit.split(CREDIT_SEPARATORS)
            .firstOrNull { it.isNotBlank() }
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        lastCredit = credit to name
        return name
    }

    @Volatile
    private var lastCredit: Pair<String, String?>? = null
}

@Serializable
data class NameEntry(
    val name: String = "",
    val sub: String? = null,
    var art: String? = null,
    var id: String? = null,
    var ms: Long = 0L,
    var plays: Int = 0,
    val key: String? = null,
)

@Serializable
data class StoredBucket(
    val version: Int = 1,
    val month: String,
    val tracks: List<TrackEntry> = emptyList(),
    val artists: List<NameEntry> = emptyList(),
    val albums: List<NameEntry> = emptyList(),
    val hours: List<Long> = List(24) { 0L },
    val days: Map<Int, Long> = emptyMap(),
)

data class RankedEntry(
    val title: String,
    val subtitle: String?,
    val artworkUrl: String?,
    val browseId: String?,
    val ms: Long,
    val plays: Int,
)

data class RankedSong(val song: Song, val ms: Long, val plays: Int)

data class TrendBar(
    val label: String,
    val ms: Long,
    val isCurrent: Boolean,
)

enum class ReplayPeriod(val chip: String) {
    TODAY("Today"),
    THIS_WEEK("This week"),
    THIS_MONTH("This month"),
    THIS_YEAR("This year"),
    ALL_TIME("All time");

    fun label(today: LocalDate): String = when (this) {
        TODAY -> "Today"
        THIS_WEEK -> "This week"
        THIS_MONTH -> YearMonth.from(today).month.name.lowercase(Locale.ROOT)
            .replaceFirstChar { it.uppercase(Locale.ROOT) } + " ${today.year}"
        THIS_YEAR -> today.year.toString()
        ALL_TIME -> "All time"
    }
}

data class ActivityCell(
    val id: String,
    val label: String,
    val sublabel: String,
    val ms: Long,
    val intensity: Float,
    val isCurrent: Boolean = false,
    val isFiller: Boolean = false,
)

data class PeriodActivityGrid(
    val period: ReplayPeriod,
    val title: String,
    val subtitle: String,
    val cells: List<ActivityCell>,
    val columns: Int,
    val maxMs: Long,
    val totalMs: Long,
)

data class ReplaySummary(
    val period: ReplayPeriod,
    val label: String,
    val totalMs: Long,
    val totalPlays: Int,
    val songs: List<RankedSong>,
    val artists: List<RankedEntry>,
    val albums: List<RankedEntry>,
    val hourOfDay: List<Long>,
    val busiestDay: String?,
    val busiestDayMs: Long,
    val distinctSongs: Int,
    val distinctArtists: Int,
    val distinctAlbums: Int,
    val since: String?,
    val trendBars: List<TrendBar> = emptyList(),
    // New Advanced Metrics
    val diversityScore: Float = 0f,
    val longestStreakDays: Int = 0,
    val topStreakArtist: String? = null,
    val finishedCount: Int = 0,
    val totalEventCount: Int = 0,
    val heatmapData: Map<String, Long> = emptyMap(),
    // Enhanced Classy Music Insights & Dynamic Activity Grid
    val activityGrid: PeriodActivityGrid? = null,
    val primeTimeHourText: String? = null,
    val primeTimeCategory: String? = null,
    val heavyRotationTitle: String? = null,
    val heavyRotationArtist: String? = null,
    val heavyRotationPlays: Int = 0,
    val earliestTracks: List<RankedSong> = emptyList(),
    val forgottenGems: List<RankedSong> = emptyList(),
) {
    val minutes: Long get() = totalMs / 60_000
    val hours: Long get() = totalMs / 3_600_000
    val isEmpty: Boolean get() = songs.isEmpty()
    val peakHour: Int? get() = hourOfDay.withIndex()
        .filter { it.value > 0 }
        .maxByOrNull { it.value }
        ?.index
    val completionRate: Float get() = if (totalEventCount == 0) 0f else finishedCount.toFloat() / totalEventCount
}

@Serializable
data class TrackEntry(
    val id: String,
    val title: String = "",
    val artist: String = "",
    var album: String? = null,
    var albumId: String? = null,
    var artistId: String? = null,
    var art: String? = null,
    var ms: Long = 0L,
    var plays: Int = 0,
    var last: Long = 0L,
)

fun TrackStat.toRankedSong(): RankedSong {
    return RankedSong(
        song = Song(
            videoId = this.videoId ?: "",
            title = this.title ?: "",
            artist = this.artist ?: "",
            thumbnailUrl = this.thumbnailUrl,
            artistId = this.artistId,
            albumId = this.albumId,
            albumName = this.albumName
        ),
        ms = this.totalMs,
        plays = this.totalPlays
    )
}
