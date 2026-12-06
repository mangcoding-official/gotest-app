package com.gotest.app.feature.mitra.data

import com.gotest.app.core.network.apiCall
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.AddToPlanBody
import com.gotest.app.feature.mitra.domain.AddToPlanReply
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.DiscoverFilters
import com.gotest.app.feature.mitra.domain.DiscoverPage
import com.gotest.app.feature.mitra.domain.DiscoverPreview
import com.gotest.app.feature.mitra.domain.MitraDiscoverRepository
import com.gotest.app.feature.mitra.domain.MitraPracticeRepository
import com.gotest.app.feature.mitra.domain.MitraSessionsRepository
import com.gotest.app.feature.mitra.domain.ParticipantsBody
import com.gotest.app.feature.mitra.domain.PortalFile
import com.gotest.app.feature.mitra.domain.PracticeBody
import com.gotest.app.feature.mitra.domain.PracticeDetailPage
import com.gotest.app.feature.mitra.domain.PracticePage
import com.gotest.app.feature.mitra.domain.SessionBody
import com.gotest.app.feature.mitra.domain.SessionDetailPage
import com.gotest.app.feature.mitra.domain.SessionsPage
import com.gotest.app.feature.mitra.domain.TargetsBody
import kotlinx.serialization.json.Json
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

/** Try Out sekolah over [MitraSessionApi] (T-058 A4-3). */
@Singleton
class ApiMitraSessionsRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraSessionsRepository {
        private val api = retrofit.create(MitraSessionApi::class.java)

        override suspend fun sessions(code: String): Result<SessionsPage> = apiCall(json) { api.sessions(code) }

        override suspend fun session(
            code: String,
            sessionId: Long,
        ): Result<SessionDetailPage> = apiCall(json) { api.session(code, sessionId) }

        override suspend fun createSession(
            code: String,
            body: SessionBody,
        ): Result<CreatedReply> = apiCall(json) { api.create(code, body) }

        override suspend fun updateParticipants(
            code: String,
            sessionId: Long,
            participants: List<Long>,
        ): Result<ActionReply> = apiCall(json) { api.participants(code, sessionId, ParticipantsBody(participants)) }

        override suspend fun cancelSession(
            code: String,
            sessionId: Long,
        ): Result<ActionReply> = apiCall(json) { api.cancel(code, sessionId) }

        override suspend fun exportSession(
            code: String,
            sessionId: Long,
        ): Result<PortalFile> =
            apiCall(json) { portalFile(api.export(code, sessionId), "hasil-try-out-$sessionId.csv", MIME_CSV) }
    }

/** Latihan sekolah over [MitraPracticeApi] (T-058 A4-3). */
@Singleton
class ApiMitraPracticeRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraPracticeRepository {
        private val api = retrofit.create(MitraPracticeApi::class.java)

        override suspend fun practice(
            code: String,
            copyFrom: Long?,
        ): Result<PracticePage> = apiCall(json) { api.practice(code, copyFrom) }

        override suspend fun practicePackage(
            code: String,
            packageId: Long,
        ): Result<PracticeDetailPage> = apiCall(json) { api.practicePackage(code, packageId) }

        override suspend fun createPractice(
            code: String,
            body: PracticeBody,
        ): Result<CreatedReply> = apiCall(json) { api.create(code, body) }

        override suspend fun updateTargets(
            code: String,
            packageId: Long,
            classIds: List<Long>,
        ): Result<ActionReply> = apiCall(json) { api.targets(code, packageId, TargetsBody(classIds)) }

        override suspend fun archivePractice(
            code: String,
            packageId: Long,
        ): Result<ActionReply> = apiCall(json) { api.archive(code, packageId) }
    }

/** Temukan Soal over [MitraDiscoverApi] (T-058 A4-3). */
@Singleton
class ApiMitraDiscoverRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraDiscoverRepository {
        private val api = retrofit.create(MitraDiscoverApi::class.java)

        override suspend fun discover(
            code: String,
            filters: DiscoverFilters,
        ): Result<DiscoverPage> = apiCall(json) { api.discover(code, filters.query()) }

        override suspend fun preview(
            code: String,
            packageId: Long,
        ): Result<DiscoverPreview> = apiCall(json) { api.preview(code, packageId) }

        override suspend fun addToPlan(
            code: String,
            packageId: Long,
            body: AddToPlanBody,
        ): Result<AddToPlanReply> = apiCall(json) { api.addToPlan(code, packageId, body) }
    }
