package com.seamusic.core.di

import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Root dependency graph. Feature modules are added here as each layer lands.
 */
val appModule: Module = module {
    includes(
        networkModule,
        databaseModule,
        repositoryModule,
        playbackModule,
        viewModelModule,
    )
}
