package com.oppositrack.data.repository

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.*
import kotlinx.coroutines.runBlocking
import kotlin.test.*
import kotlin.time.Clock

/**
 * Quick smoke tests for all Fake Repositories.
 *
 * ✅ NO DATABASE CONNECTION REQUIRED
 * ✅ FAST EXECUTION (~10ms total)
 *
 * Run with: ./gradlew test --tests "FakeRepositoriesQuickTest"
 */
class FakeRepositoriesQuickTest {

    // =========================================================================
    // TRAINING REPOSITORY TESTS
    // =========================================================================

    @Test
    fun `FakeTrainingRepository - basic operations work`() = runBlocking {
        val repository = FakeTrainingRepository()

        // READ: Get pre-populated trainings
        val clientTrainings = repository.getTrainingsForClient("fake-client-1")
        assertTrue(clientTrainings.isSuccess)
        assertEquals(2, clientTrainings.getOrNull()!!.size)

        // CREATE: Add new training
        val createResult = repository.createTraining(
            clientId = "test-client",
            trainerId = "test-trainer",
            groupId = null,
            trainingType = TrainingType.FREE,
            title = "New Training",
            description = "Test description",
            physicalTestId = null,
            scheduledDate = Clock.System.now(),
            exercises = listOf(
                TrainingExercise(
                    id = "",
                    trainingId = "",
                    exerciseName = "Press banca",
                    physicalTestId = null,
                    targetValue = 200.0,
                    sets = 3,
                    repetitions = 10,
                    notes = "Test exercise",
                    orderIndex = 1
                )
            )
        )
        assertTrue(createResult.isSuccess)
        val newTraining = createResult.getOrNull()!!
        assertEquals("New Training", newTraining.title)
        assertEquals(1, newTraining.exercises.size)

        // UPDATE: Change status
        val updateResult = repository.completeTraining(newTraining.id)
        assertTrue(updateResult.isSuccess)
        assertEquals(TrainingStatus.COMPLETED, updateResult.getOrNull()!!.status)
        assertNotNull(updateResult.getOrNull()!!.completedAt)

        // DELETE
        val deleteResult = repository.deleteTraining(newTraining.id)
        assertTrue(deleteResult.isSuccess)

        println("✅ FakeTrainingRepository: All operations work")
    }

    @Test
    fun `FakeTrainingRepository - filter by status works`() = runBlocking {
        val repository = FakeTrainingRepository()

        val scheduled = repository.getTrainingsForClient(
            clientId = "fake-client-1",
            status = TrainingStatus.SCHEDULED
        ).getOrNull()!!
        assertEquals(1, scheduled.size, "Should have 1 SCHEDULED training")

        val completed = repository.getTrainingsForClient(
            clientId = "fake-client-1",
            status = TrainingStatus.COMPLETED
        ).getOrNull()!!
        assertEquals(1, completed.size, "Should have 1 COMPLETED training")

        println("✅ FakeTrainingRepository: Status filtering works")
    }

    @Test
    fun `FakeTrainingRepository - getTrainingsForClientBasic returns trainings without details`() = runBlocking {
        val repository = FakeTrainingRepository()

        val result = repository.getTrainingsForClientBasic("fake-client-1")
        assertTrue(result.isSuccess)
        assertEquals(2, result.getOrNull()!!.size)

        println("✅ FakeTrainingRepository: Basic query works")
    }

    @Test
    fun `FakeTrainingRepository - getTrainingsForClients returns all clients trainings`() = runBlocking {
        val repository = FakeTrainingRepository()

        val result = repository.getTrainingsForClients(
            listOf("fake-client-1", "other-client")
        )
        assertTrue(result.isSuccess)
        // Only fake-client-1 has data
        assertEquals(2, result.getOrNull()!!.size)

        println("✅ FakeTrainingRepository: Multi-client query works")
    }

    @Test
    fun `FakeTrainingRepository - clearTrainerFromClientTrainings unlinks trainer`() = runBlocking {
        val repository = FakeTrainingRepository()

        val beforeClear = repository.getTrainingsForTrainer("fake-trainer-1").getOrNull()!!
        assertEquals(2, beforeClear.size, "Trainer has 2 trainings")

        val clearResult = repository.clearTrainerFromClientTrainings(
            clientId = "fake-client-1",
            trainerId = "fake-trainer-1"
        )
        assertTrue(clearResult.isSuccess)

        // After clearing, trainings still belong to client but not to trainer
        val trainerTrainings = repository.getTrainingsForTrainer("fake-trainer-1").getOrNull()!!
        assertEquals(0, trainerTrainings.size, "Trainer should have no trainings after clearing")

        println("✅ FakeTrainingRepository: clearTrainerFromClientTrainings works")
    }

    @Test
    fun `FakeTrainingRepository - comments and attachments`() = runBlocking {
        val repository = FakeTrainingRepository()

        // Add comment
        val commentResult = repository.addComment(
            trainingId = "fake-training-1",
            authorId = "test-user",
            content = "Great session!"
        )
        assertTrue(commentResult.isSuccess)
        assertEquals("Great session!", commentResult.getOrNull()!!.content)

        // Add attachment
        val attachmentResult = repository.addAttachment(
            trainingId = "fake-training-1",
            uploadedBy = "test-user",
            fileName = "photo.jpg",
            fileData = byteArrayOf(1, 2, 3, 4),
            fileType = AttachmentType.IMAGE
        )
        assertTrue(attachmentResult.isSuccess)
        assertEquals("photo.jpg", attachmentResult.getOrNull()!!.fileName)
        assertEquals(4L, attachmentResult.getOrNull()!!.fileSize)

        // Verify they're included in training
        val training = repository.getTrainingById("fake-training-1").getOrNull()!!
        assertTrue(training.comments.size >= 2, "Should have at least 2 comments")
        assertTrue(training.attachments.size >= 1, "Should have at least 1 attachment")

        println("✅ FakeTrainingRepository: Comments and attachments work")
    }

    @Test
    fun `FakeTrainingRepository - non-existent training returns error`() = runBlocking {
        val repository = FakeTrainingRepository()

        val result = repository.getTrainingById("non-existent")
        assertTrue(result.isError)

        println("✅ FakeTrainingRepository: Error handling works")
    }

    // =========================================================================
    // USER REPOSITORY TESTS
    // =========================================================================

    @Test
    fun `FakeUserRepository - basic operations work`() = runBlocking {
        val repository = FakeUserRepository()

        // READ: Get pre-populated user
        val userResult = repository.getUserById("fake-client-1")
        assertTrue(userResult.isSuccess)
        assertEquals("Test Client", userResult.getOrNull()!!.name)
        assertEquals(UserRole.CLIENT, userResult.getOrNull()!!.role)

        // UPDATE: Change profile
        val updateResult = repository.updateProfile(
            userId = "fake-client-1",
            name = "Updated Name",
            phoneNumber = "+34 999 888 777",
            profileImageUrl = null
        )
        assertTrue(updateResult.isSuccess)
        assertEquals("Updated Name", updateResult.getOrNull()!!.name)
        assertEquals("+34 999 888 777", updateResult.getOrNull()!!.phoneNumber)

        // SEARCH: Find users
        val searchResult = repository.searchUsers("client", limit = 10)
        assertTrue(searchResult.isSuccess)
        assertTrue(searchResult.getOrNull()!!.size >= 2, "Should find at least 2 clients")

        println("✅ FakeUserRepository: All operations work")
    }

    @Test
    fun `FakeUserRepository - subscription management`() = runBlocking {
        val repository = FakeUserRepository()

        val user = repository.getUserById("fake-client-1").getOrNull()!!
        assertEquals(SubscriptionType.FREE, user.subscriptionType)
        assertNull(user.subscriptionExpiresAt)
        assertFalse(user.hasActiveSubscription)

        val upgradeResult = repository.updateSubscription(
            userId = "fake-client-1",
            subscriptionType = SubscriptionType.TRAINER_PRO
        )
        assertTrue(upgradeResult.isSuccess)
        val upgraded = upgradeResult.getOrNull()!!
        assertEquals(SubscriptionType.TRAINER_PRO, upgraded.subscriptionType)
        assertNotNull(upgraded.subscriptionExpiresAt)
        assertTrue(upgraded.hasActiveSubscription)

        println("✅ FakeUserRepository: Subscription management works")
    }

    @Test
    fun `FakeUserRepository - profile image upload`() = runBlocking {
        val repository = FakeUserRepository()

        val imageData = byteArrayOf(1, 2, 3, 4, 5)
        val uploadResult = repository.uploadProfileImage(
            userId = "fake-client-1",
            imageData = imageData
        )

        assertTrue(uploadResult.isSuccess)
        val imageUrl = uploadResult.getOrNull()!!
        assertTrue(imageUrl.contains("profile-images"))
        assertTrue(imageUrl.contains("fake-client-1"))

        val user = repository.getUserById("fake-client-1").getOrNull()!!
        assertEquals(imageUrl, user.profileImageUrl)

        val storedImage = repository.getUploadedImage("fake-client-1")
        assertNotNull(storedImage)
        assertContentEquals(imageData, storedImage)

        println("✅ FakeUserRepository: Image upload works")
    }

    @Test
    fun `FakeUserRepository - updateTrainer links and unlinks trainer`() = runBlocking {
        val repository = FakeUserRepository()

        // Link trainer
        val linkResult = repository.updateTrainer("fake-client-1", "fake-trainer-1")
        assertTrue(linkResult.isSuccess)
        assertEquals("fake-trainer-1", linkResult.getOrNull()!!.trainerId)
        assertTrue(linkResult.getOrNull()!!.hasTrainerAssigned)

        // Unlink trainer
        val unlinkResult = repository.updateTrainer("fake-client-1", null)
        assertTrue(unlinkResult.isSuccess)
        assertNull(unlinkResult.getOrNull()!!.trainerId)
        assertFalse(unlinkResult.getOrNull()!!.hasTrainerAssigned)

        println("✅ FakeUserRepository: Trainer link/unlink works")
    }

    @Test
    fun `FakeUserRepository - getClientsByTrainerId returns assigned clients`() = runBlocking {
        val repository = FakeUserRepository()

        // fake-client-2 is pre-configured with trainerId = fake-trainer-1
        val clients = repository.getClientsByTrainerId("fake-trainer-1").getOrNull()!!
        assertEquals(1, clients.size, "Trainer should have 1 assigned client")
        assertEquals("fake-client-2", clients[0].id)

        println("✅ FakeUserRepository: getClientsByTrainerId works")
    }

    @Test
    fun `FakeUserRepository - updateOpposition sets gender and age`() = runBlocking {
        val repository = FakeUserRepository()

        val result = repository.updateOpposition(
            userId = "fake-client-1",
            oppositionId = "some-opposition",
            gender = Gender.MALE,
            age = 28
        )

        assertTrue(result.isSuccess)
        val user = result.getOrNull()!!
        assertEquals("some-opposition", user.oppositionId)
        assertEquals(Gender.MALE, user.gender)
        assertEquals(28, user.age)
        assertTrue(user.hasOppositionConfigured)

        println("✅ FakeUserRepository: updateOpposition works")
    }

    @Test
    fun `FakeUserRepository - searchUsers returns empty for blank query`() = runBlocking {
        val repository = FakeUserRepository()

        val result = repository.searchUsers("   ", limit = 10)
        assertTrue(result.isSuccess)
        assertTrue(result.getOrNull()!!.isEmpty(), "Blank search should return empty")

        println("✅ FakeUserRepository: Blank search returns empty")
    }

    // =========================================================================
    // GROUP REPOSITORY TESTS
    // =========================================================================

    @Test
    fun `FakeGroupRepository - basic operations work`() = runBlocking {
        val repository = FakeGroupRepository()

        // READ: Get pre-populated groups
        val trainerGroups = repository.getGroupsForTrainer("fake-trainer-1")
        assertTrue(trainerGroups.isSuccess)
        assertEquals(2, trainerGroups.getOrNull()!!.size)

        // CREATE: New group
        val createResult = repository.createGroup(
            trainerId = "test-trainer",
            name = "New Test Group",
            description = "A test group",
            maxMembers = 5,
            oppositionTypeId = null
        )
        assertTrue(createResult.isSuccess)
        val newGroup = createResult.getOrNull()!!
        assertEquals("New Test Group", newGroup.name)
        assertEquals(6, newGroup.invitationCode.length)
        assertTrue(newGroup.isActive)

        // UPDATE: Change group
        val updateResult = repository.updateGroup(
            groupId = newGroup.id,
            name = "Updated Group Name",
            description = null,
            maxMembers = 10,
            isActive = null
        )
        assertTrue(updateResult.isSuccess)
        assertEquals("Updated Group Name", updateResult.getOrNull()!!.name)
        assertEquals(10, updateResult.getOrNull()!!.maxMembers)

        // DELETE
        val deleteResult = repository.deleteGroup(newGroup.id)
        assertTrue(deleteResult.isSuccess)

        println("✅ FakeGroupRepository: All operations work")
    }

    @Test
    fun `FakeGroupRepository - join group flow`() = runBlocking {
        val repository = FakeGroupRepository()

        val group = repository.createGroup(
            trainerId = "test-trainer",
            name = "Join Test Group",
            description = null,
            maxMembers = 3,
            oppositionTypeId = null
        ).getOrNull()!!

        val joinResult = repository.joinGroup(
            clientId = "test-client",
            invitationCode = group.invitationCode
        )
        assertTrue(joinResult.isSuccess)
        val membership = joinResult.getOrNull()!!
        assertEquals(group.id, membership.groupId)
        assertEquals("test-client", membership.clientId)
        assertEquals(MembershipStatus.ACTIVE, membership.status)

        val members = repository.getGroupMembers(group.id).getOrNull()!!
        assertEquals(1, members.size)

        println("✅ FakeGroupRepository: Join group works")
    }

    @Test
    fun `FakeGroupRepository - duplicate join prevented`() = runBlocking {
        val repository = FakeGroupRepository()

        val joinResult = repository.joinGroup(
            clientId = "fake-client-1",
            invitationCode = "TEST01"
        )

        assertTrue(joinResult.isError)
        assertTrue((joinResult as Result.Error).message?.contains("miembro") == true)

        println("✅ FakeGroupRepository: Duplicate prevention works")
    }

    @Test
    fun `FakeGroupRepository - max members limit enforced`() = runBlocking {
        val repository = FakeGroupRepository()

        val joinResult = repository.joinGroup(
            clientId = "test-client-new",
            invitationCode = "FULL01"
        )

        assertTrue(joinResult.isError)
        assertTrue((joinResult as Result.Error).message?.contains("completo") == true)

        println("✅ FakeGroupRepository: Max members limit works")
    }

    @Test
    fun `FakeGroupRepository - leave and remove member`() = runBlocking {
        val repository = FakeGroupRepository()

        val group = repository.createGroup(
            trainerId = "test-trainer",
            name = "Leave Test Group",
            description = null,
            maxMembers = null,
            oppositionTypeId = null
        ).getOrNull()!!

        val membership = repository.joinGroup(
            clientId = "test-client-leave",
            invitationCode = group.invitationCode
        ).getOrNull()!!

        val leaveResult = repository.leaveGroup(membership.id)
        assertTrue(leaveResult.isSuccess)

        val members = repository.getGroupMembers(group.id).getOrNull()!!
        assertTrue(members.none { it.id == "test-client-leave" })

        // Join again with a different client, then remove
        repository.joinGroup(
            clientId = "test-client-remove",
            invitationCode = group.invitationCode
        ).getOrNull()!!

        val removeResult = repository.removeMember(group.id, "test-client-remove")
        assertTrue(removeResult.isSuccess)

        val membersAfterRemove = repository.getGroupMembers(group.id).getOrNull()!!
        assertTrue(membersAfterRemove.none { it.id == "test-client-remove" })

        println("✅ FakeGroupRepository: Leave and remove work")
    }

    @Test
    fun `FakeGroupRepository - addMemberToGroup works directly`() = runBlocking {
        val repository = FakeGroupRepository()

        val group = repository.createGroup(
            trainerId = "test-trainer",
            name = "Direct Add Group",
            description = null,
            maxMembers = 5,
            oppositionTypeId = null
        ).getOrNull()!!

        val addResult = repository.addMemberToGroup(group.id, "direct-client")
        assertTrue(addResult.isSuccess)
        assertEquals("direct-client", addResult.getOrNull()!!.clientId)

        // Verify member count
        assertEquals(1, repository.getActiveMembersCount(group.id))

        println("✅ FakeGroupRepository: addMemberToGroup works")
    }

    @Test
    fun `FakeGroupRepository - updateGroup clears opposition`() = runBlocking {
        val repository = FakeGroupRepository()

        val updateResult = repository.updateGroup(
            groupId = "fake-group-1",
            clearOpposition = true
        )
        assertTrue(updateResult.isSuccess)
        assertNull(updateResult.getOrNull()!!.oppositionTypeId)

        println("✅ FakeGroupRepository: clearOpposition works")
    }

    @Test
    fun `FakeGroupRepository - getGroupByInvitationCode finds group`() = runBlocking {
        val repository = FakeGroupRepository()

        val result = repository.getGroupByInvitationCode("TEST01")
        assertTrue(result.isSuccess)
        assertEquals("fake-group-1", result.getOrNull()!!.id)

        val notFound = repository.getGroupByInvitationCode("INVALID")
        assertTrue(notFound.isError)

        println("✅ FakeGroupRepository: getGroupByInvitationCode works")
    }

    // =========================================================================
    // COMPREHENSIVE TEST
    // =========================================================================

    @Test
    fun `All Fake Repositories work together`() = runBlocking {
        val trainingRepo = FakeTrainingRepository()
        val userRepo = FakeUserRepository()
        val groupRepo = FakeGroupRepository()

        val user = userRepo.getUserById("fake-client-1").getOrNull()!!
        val groups = groupRepo.getGroupsForClient(user.id).getOrNull()!!
        val trainings = trainingRepo.getTrainingsForClient(user.id).getOrNull()!!

        assertNotNull(user)
        assertTrue(groups.isNotEmpty())
        assertTrue(trainings.isNotEmpty())

        println("✅ All Fake Repositories: Work together seamlessly")
        println("   User: ${user.name}")
        println("   Groups: ${groups.size}")
        println("   Trainings: ${trainings.size}")
    }
}
