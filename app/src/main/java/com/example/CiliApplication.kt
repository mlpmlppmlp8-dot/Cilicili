package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.data.local.CiliDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.BiliNetworkModule
import com.example.data.repository.BiliRepository

class AppContainer(application: Application) {
    private val database: CiliDatabase by lazy { CiliDatabase.getInstance(application) }

    val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(application)
    }

    val biliRepository: BiliRepository by lazy {
        BiliNetworkModule.init()
        BiliRepository(
            api = BiliNetworkModule.apiService,
            wbiSigner = BiliNetworkModule.wbiSigner,
            favoriteDao = database.favoriteDao(),
            watchHistoryDao = database.watchHistoryDao(),
            searchHistoryDao = database.searchHistoryDao()
        )
    }
}

class CiliApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        BiliNetworkModule.init()
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader {
        return BiliNetworkModule.buildImageLoader(this)
    }
}
