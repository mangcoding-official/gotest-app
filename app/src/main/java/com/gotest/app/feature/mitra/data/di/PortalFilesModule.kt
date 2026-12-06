package com.gotest.app.feature.mitra.data.di

import com.gotest.app.feature.mitra.data.PortalDownloads
import com.gotest.app.feature.mitra.data.PortalFileSaver
import com.gotest.app.feature.mitra.data.PortalUploadReader
import com.gotest.app.feature.mitra.data.PortalUploads
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Portal downloads go to Downloads, and Unggah Daftar reads the picked file, in every build. */
@Module
@InstallIn(SingletonComponent::class)
interface PortalFilesModule {
    @Binds fun bindPortalDownloads(impl: PortalFileSaver): PortalDownloads

    @Binds fun bindPortalUploads(impl: PortalUploadReader): PortalUploads
}
