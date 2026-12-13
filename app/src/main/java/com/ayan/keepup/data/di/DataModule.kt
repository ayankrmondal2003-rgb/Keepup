package com.ayan.keepup.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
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
import com.ayan.keepup.data.storage.AndroidSegmentFileStore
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
}
