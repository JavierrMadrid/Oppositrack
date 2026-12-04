package com.oppositrack.domain

import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.domain.model.AttachmentType
import com.oppositrack.domain.usecase.training.AddSessionMediaUseCase
import com.oppositrack.domain.usecase.training.DeleteSessionMediaUseCase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * Tests de las notas de voz y vídeos cortos anclados a una sesión (P-17) con
 * [FakeTrainingRepository]: sin red ni Supabase.
 */
class SessionMediaUseCaseTest {

    private lateinit var repository: FakeTrainingRepository
    private lateinit var addMedia: AddSessionMediaUseCase
    private lateinit var deleteMedia: DeleteSessionMediaUseCase

    @BeforeTest
    fun setup() {
        repository = FakeTrainingRepository()
        addMedia = AddSessionMediaUseCase(repository)
        deleteMedia = DeleteSessionMediaUseCase(repository)
    }

    @AfterTest
    fun teardown() {
        repository.clear()
    }

    // =========================================================================
    // ALTA
    // =========================================================================

    @Test
    fun addAudioStoresSignedUrlDurationAndPath() = runBlocking {
        val result = addMedia(
            AddSessionMediaUseCase.Params(
                trainingId = TRAINING_ID,
                uploadedBy = CLIENT_ID,
                fileName = "nota de voz.m4a",
                mimeType = "audio/mp4",
                fileData = ByteArray(2_048) { 1 },
                durationSeconds = 24
            )
        )

        assertTrue(result.isSuccess)
        val attachment = result.getOrNull()!!
        assertEquals(AttachmentType.AUDIO, attachment.fileType)
        assertEquals(24, attachment.durationSeconds)
        assertEquals("audio/mp4", attachment.mimeType)
        val storagePath = assertNotNull(attachment.storagePath)
        assertTrue(storagePath.startsWith("$TRAINING_ID/"))
        assertTrue(storagePath.endsWith(".m4a"))
        assertTrue(attachment.fileUrl.startsWith("fake-signed://"))
        assertEquals(2_048L, attachment.fileSize)
    }

    @Test
    fun addVideoStoresVideoType() = runBlocking {
        val result = addMedia(
            AddSessionMediaUseCase.Params(
                trainingId = TRAINING_ID,
                uploadedBy = TRAINER_ID,
                fileName = "correccion.mp4",
                mimeType = "video/mp4; codecs=avc1",
                fileData = ByteArray(1_024),
                durationSeconds = 30
            )
        )

        assertTrue(result.isSuccess)
        val attachment = result.getOrNull()!!
        assertEquals(AttachmentType.VIDEO, attachment.fileType)
        assertEquals("video/mp4", attachment.mimeType)
        assertEquals(30, attachment.durationSeconds)
    }

    @Test
    fun addMediaAcceptsUnknownDuration() = runBlocking {
        val result = addMedia(
            AddSessionMediaUseCase.Params(
                trainingId = TRAINING_ID,
                uploadedBy = CLIENT_ID,
                fileName = "nota.mp3",
                mimeType = "AUDIO/MPEG",
                fileData = ByteArray(10)
            )
        )

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull()!!.durationSeconds)
    }

    @Test
    fun addMediaRejectsImageAndPdfMime() = runBlocking {
        listOf("image/jpeg", "application/pdf", "application/octet-stream").forEach { mime ->
            val result = addMedia(
                AddSessionMediaUseCase.Params(
                    trainingId = TRAINING_ID,
                    uploadedBy = CLIENT_ID,
                    fileName = "archivo.bin",
                    mimeType = mime,
                    fileData = ByteArray(10)
                )
            )

            assertTrue(result.isError, "Debe rechazar $mime")
            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        }
    }

    @Test
    fun addMediaRejectsFileLargerThan25Mb() = runBlocking {
        val result = addMedia(
            AddSessionMediaUseCase.Params(
                trainingId = TRAINING_ID,
                uploadedBy = CLIENT_ID,
                fileName = "demasiado-largo.m4a",
                mimeType = "audio/mp4",
                fileData = ByteArray(AddSessionMediaUseCase.MAX_SIZE_BYTES.toInt() + 1)
            )
        )

        assertTrue(result.isError)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun addMediaRejectsEmptyFile() = runBlocking {
        val result = addMedia(
            AddSessionMediaUseCase.Params(
                trainingId = TRAINING_ID,
                uploadedBy = CLIENT_ID,
                fileName = "vacio.m4a",
                mimeType = "audio/mp4",
                fileData = byteArrayOf()
            )
        )

        assertTrue(result.isError)
    }

    @Test
    fun addMediaRejectsDurationOutOfRange() = runBlocking {
        listOf(0, 61, -1).forEach { duration ->
            val result = addMedia(
                AddSessionMediaUseCase.Params(
                    trainingId = TRAINING_ID,
                    uploadedBy = CLIENT_ID,
                    fileName = "nota.m4a",
                    mimeType = "audio/mp4",
                    fileData = ByteArray(10),
                    durationSeconds = duration
                )
            )

            assertTrue(result.isError, "Debe rechazar duración $duration")
        }
    }

    @Test
    fun addMediaRejectsBlankTraining() = runBlocking {
        val result = addMedia(
            AddSessionMediaUseCase.Params(
                trainingId = "  ",
                uploadedBy = CLIENT_ID,
                fileName = "nota.m4a",
                mimeType = "audio/mp4",
                fileData = ByteArray(10)
            )
        )

        assertTrue(result.isError)
    }

    @Test
    fun addMediaPropagatesRepositoryFailure() = runBlocking {
        repository.failAddAttachment = IllegalStateException("network down")

        val result = addMedia(
            AddSessionMediaUseCase.Params(
                trainingId = TRAINING_ID,
                uploadedBy = CLIENT_ID,
                fileName = "nota.m4a",
                mimeType = "audio/mp4",
                fileData = ByteArray(10)
            )
        )

        assertTrue(result.isError)
        assertEquals("network down", result.exceptionOrNull()?.message)
    }

    // =========================================================================
    // LECTURA
    // =========================================================================

    @Test
    fun attachmentsAreListedOnlyForTheirTraining() = runBlocking {
        addMedia(
            AddSessionMediaUseCase.Params(
                trainingId = TRAINING_ID,
                uploadedBy = CLIENT_ID,
                fileName = "uno.m4a",
                mimeType = "audio/mp4",
                fileData = ByteArray(10),
                durationSeconds = 10
            )
        )
        addMedia(
            AddSessionMediaUseCase.Params(
                trainingId = OTHER_TRAINING_ID,
                uploadedBy = CLIENT_ID,
                fileName = "dos.m4a",
                mimeType = "audio/mp4",
                fileData = ByteArray(10),
                durationSeconds = 12
            )
        )

        val list = repository.getAttachments(TRAINING_ID)

        assertTrue(list.isSuccess)
        assertEquals(1, list.getOrNull()!!.size)
        assertEquals("uno.m4a", list.getOrNull()!!.first().fileName)

        val training = repository.getTrainingById(TRAINING_ID).getOrNull()!!
        assertEquals(1, training.attachments.size)
    }

    @Test
    fun emptyTrainingReturnsEmptyAttachmentList() = runBlocking {
        val list = repository.getAttachments(OTHER_TRAINING_ID)

        assertTrue(list.isSuccess)
        assertTrue(list.getOrNull()!!.isEmpty())
    }

    // =========================================================================
    // BORRADO
    // =========================================================================

    @Test
    fun uploaderCanDeleteOwnAttachment() = runBlocking {
        val attachment = addAttachment()
        repository.currentUserId = CLIENT_ID

        val result = deleteMedia(DeleteSessionMediaUseCase.Params(attachment.id))

        assertTrue(result.isSuccess)
        assertTrue(repository.getAttachments(TRAINING_ID).getOrNull()!!.isEmpty())
    }

    @Test
    fun trainerCanDeleteClientAttachment() = runBlocking {
        val attachment = addAttachment()
        repository.currentUserId = TRAINER_ID

        val result = deleteMedia(DeleteSessionMediaUseCase.Params(attachment.id))

        assertTrue(result.isSuccess)
        assertTrue(repository.getAttachments(TRAINING_ID).getOrNull()!!.isEmpty())
    }

    @Test
    fun anotherUserCannotDeleteAttachment() = runBlocking {
        val attachment = addAttachment()
        repository.currentUserId = "otro-usuario"

        val result = deleteMedia(DeleteSessionMediaUseCase.Params(attachment.id))

        assertTrue(result.isError)
        assertEquals(1, repository.getAttachments(TRAINING_ID).getOrNull()!!.size)
        assertFalse(result.isSuccess)
    }

    @Test
    fun deletingMissingAttachmentFails() = runBlocking {
        repository.currentUserId = CLIENT_ID

        val result = deleteMedia(DeleteSessionMediaUseCase.Params("no-existe"))

        assertTrue(result.isError)
    }

    @Test
    fun deletingWithBlankIdFails() = runBlocking {
        val result = deleteMedia(DeleteSessionMediaUseCase.Params("  "))

        assertTrue(result.isError)
    }

    private suspend fun addAttachment() = addMedia(
        AddSessionMediaUseCase.Params(
            trainingId = TRAINING_ID,
            uploadedBy = CLIENT_ID,
            fileName = "nota.m4a",
            mimeType = "audio/mp4",
            fileData = ByteArray(10),
            durationSeconds = 20
        )
    ).getOrNull()!!

    private companion object {
        const val TRAINING_ID = "fake-training-1"
        const val OTHER_TRAINING_ID = "fake-training-2"
        const val CLIENT_ID = "fake-client-1"
        const val TRAINER_ID = "fake-trainer-1"
    }
}
