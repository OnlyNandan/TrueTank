package com.truetank.app.di

import android.content.Context
import androidx.room.Room
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.truetank.app.data.local.TrueTankDatabase
import com.truetank.app.data.repository.CommunityRepositoryImpl
import com.truetank.app.data.repository.MaintenanceRepositoryImpl
import com.truetank.app.data.repository.RefuelRepositoryImpl
import com.truetank.app.data.repository.StationRepositoryImpl
import com.truetank.app.data.repository.VehicleRepositoryImpl
import com.truetank.app.domain.ocr.MlKitSevenSegmentRecognizer
import com.truetank.app.domain.ocr.SevenSegmentRecognizer
import com.truetank.app.domain.repository.CommunityRepository
import com.truetank.app.domain.repository.MaintenanceRepository
import com.truetank.app.domain.repository.RefuelRepository
import com.truetank.app.domain.repository.StationRepository
import com.truetank.app.domain.repository.VehicleRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): TrueTankDatabase =
        Room.databaseBuilder(context, TrueTankDatabase::class.java, "truetank.db")
            .fallbackToDestructiveMigration()
            .build()
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()

    @Provides
    @Singleton
    fun provideGson(): Gson = GsonBuilder().create()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AppBindingsModule {
    @Binds
    @Singleton
    abstract fun bindStationRepository(impl: StationRepositoryImpl): StationRepository

    @Binds
    @Singleton
    abstract fun bindRefuelRepository(impl: RefuelRepositoryImpl): RefuelRepository

    @Binds
    @Singleton
    abstract fun bindVehicleRepository(impl: VehicleRepositoryImpl): VehicleRepository

    @Binds
    @Singleton
    abstract fun bindMaintenanceRepository(impl: MaintenanceRepositoryImpl): MaintenanceRepository

    @Binds
    @Singleton
    abstract fun bindCommunityRepository(impl: CommunityRepositoryImpl): CommunityRepository

    @Binds
    @Singleton
    abstract fun bindSevenSegmentRecognizer(impl: MlKitSevenSegmentRecognizer): SevenSegmentRecognizer
}

