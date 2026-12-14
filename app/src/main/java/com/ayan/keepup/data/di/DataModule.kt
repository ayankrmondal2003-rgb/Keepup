package com.ayan.keepup.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.ayan.keepup.core.util.AmbientPlayer
import com.ayan.keepup.core.util.AndroidHaptics
import com.ayan.keepup.data.sound.ExoAmbientPlayer
import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.ApplicationScope
import com.ayan.keepup.core.util.Haptics
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.core.util.LogcatLogger
import com.ayan.keepup.core.util.SystemTimeSource
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.data.db.FocusDatabase
import com.ayan.keepup.data.db.SegmentDao
import com.ayan.keepup.data.db.SessionDao
import com.ayan.keepup.data.db.SessionEventDao
import com.ayan.keepup.data.db.TodoDao
import com.ayan.keepup.data.repository.DataStoreSettingsRepository
import com.ayan.keepup.data.repository.RoomSessionRepository
import com.ayan.keepup.data.repository.RoomTodoRepository
import com.ayan.keepup.data.camera.CameraSegmentRecorder
import com.ayan.keepup.data.storage.AndroidSegmentFileStore
import com.ayan.keepup.data.storage.AndroidThumbnailExtractor
import com.ayan.keepup.data.storage.AndroidGallery
import com.ayan.keepup.data.timelapse.AndroidStoryMaker
import com.ayan.keepup.data.timelapse.AndroidTimelapseEngine
import com.ayan.keepup.data.storage.RecordingStorage
import com.ayan.keepup.domain.repository.ThumbnailExtractor
import com.ayan.keepup.domain.repository.TimelapseEngine
import com.ayan.keepup.domain.repository.StoryMaker
import com.ayan.keepup.domain.repository.Gallery
import com.ayan.keepup.domain.recording.SegmentRecorder
import com.ayan.keepup.domain.repository.RecordingFiles
import com.ayan.keepup.domain.repository.SegmentFileStore
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.repository.TodoRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

/** Tells Hilt how to build the database and which class implements each interface. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): FocusDatabase =
        Room.databaseBuilder(context, FocusDatabase::class.java, FocusDatabase.NAME).build()

    @Provides fun provideSessionDao(db: FocusDatabase): SessionDao = db.sessionDao()
    @Provides fun provideSegmentDao(db: FocusDatabase): SegmentDao = db.segmentDao()
    @Provides fun provideSessionEventDao(db: FocusDatabase): SessionEventDao = db.sessionEventDao()
    @Provides fun provideTodoDao(db: FocusDatabase): TodoDao = db.todoDao()

    /** Only one DataStore may exist per file, hence @Singleton. */
    @Provides
    @Singleton
    fun provideSettingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }
}

/** App-wide coroutine plumbing for the recording engine. */
@Module
@InstallIn(SingletonComponent::class)
object CoroutinesModule {
    /**
     * Lives as long as the process. SupervisorJob: one failed job doesn't cancel the
     * others. Main.immediate: CameraX must be called from the main thread.
     */
    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Provides
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
    @Binds @Singleton
    abstract fun bindSessionRepository(impl: RoomSessionRepository): SessionRepository

    @Binds @Singleton
    abstract fun bindTodoRepository(impl: RoomTodoRepository): TodoRepository

    @Binds @Singleton
    abstract fun bindSettingsRepository(impl: DataStoreSettingsRepository): SettingsRepository

    @Binds @Singleton
    abstract fun bindSegmentFileStore(impl: AndroidSegmentFileStore): SegmentFileStore

    @Binds @Singleton
    abstract fun bindTimeSource(impl: SystemTimeSource): TimeSource

    @Binds @Singleton
    abstract fun bindSegmentRecorder(impl: CameraSegmentRecorder): SegmentRecorder

    @Binds @Singleton
    abstract fun bindRecordingFiles(impl: RecordingStorage): RecordingFiles

    @Binds @Singleton
    abstract fun bindLogger(impl: LogcatLogger): AppLogger

    @Binds
    abstract fun bindThumbnailExtractor(impl: AndroidThumbnailExtractor): ThumbnailExtractor

    @Binds
    abstract fun bindTimelapseEngine(impl: AndroidTimelapseEngine): TimelapseEngine

    @Binds
    abstract fun bindStoryMaker(impl: AndroidStoryMaker): StoryMaker

    @Binds
    abstract fun bindGallery(impl: AndroidGallery): Gallery

    @Binds
    abstract fun bindHaptics(impl: AndroidHaptics): Haptics

    @Binds
    abstract fun bindAmbientPlayer(impl: ExoAmbientPlayer): AmbientPlayer
}
