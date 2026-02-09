/*
package com.oppositrack.data.repository

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.*
import kotlinx.coroutines.runBlocking
import kotlin.test.*
import kotlin.time.Clock

*/
/**
 * Quick smoke tests for all Fake Repositories
 *
 * ✅ NO DATABASE CONNECTION REQUIRED
 * ✅ NO SUPABASE QUOTA CONSUMED
 * ✅ FAST EXECUTION (~10ms total)
 *
 * Run with: ./gradlew test --tests "FakeRepositoriesQuickTest"
 *//*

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
                    physicalTestId = "test-physical-test",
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
        assertTrue(training.comments.size >= 2) // 1 pre-populated + 1 new
        assertTrue(training.attachments.size >= 1)

        println("✅ FakeTrainingRepository: Comments and attachments work")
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
        assertTrue(searchResult.getOrNull()!!.size >= 2) // At least 2 clients

        println("✅ FakeUserRepository: All operations work")
    }

    @Test
    fun `FakeUserRepository - subscription management`() = runBlocking {
        val repository = FakeUserRepository()

        // Get user with FREE subscription
        val user = repository.getUserById("fake-client-1").getOrNull()!!
        assertEquals(SubscriptionType.FREE, user.subscriptionType)
        assertNull(user.subscriptionExpiresAt)
        assertFalse(user.hasActiveSubscription)

        // Upgrade to TRAINER_PRO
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

        // Upload image
        val imageData = byteArrayOf(1, 2, 3, 4, 5)
        val uploadResult = repository.uploadProfileImage(
            userId = "fake-client-1",
            imageData = imageData
        )

        assertTrue(uploadResult.isSuccess)
        val imageUrl = uploadResult.getOrNull()!!
        assertTrue(imageUrl.contains("profile-images"))
        assertTrue(imageUrl.contains("fake-client-1"))

        // Verify user profile was updated
        val user = repository.getUserById("fake-client-1").getOrNull()!!
        assertEquals(imageUrl, user.profileImageUrl)

        // Verify image was stored
        val storedImage = repository.getUploadedImage("fake-client-1")
        assertNotNull(storedImage)
        assertContentEquals(imageData, storedImage)

        println("✅ FakeUserRepository: Image upload works")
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

        // Create group
        val group = repository.createGroup(
            trainerId = "test-trainer",
            name = "Join Test Group",
            description = null,
            maxMembers = 3,
            oppositionTypeId = null
        ).getOrNull()!!

        // Client joins
        val joinResult = repository.joinGroup(
            clientId = "test-client",
            invitationCode = group.invitationCode
        )
        assertTrue(joinResult.isSuccess)
        val membership = joinResult.getOrNull()!!
        assertEquals(group.id, membership.groupId)
        assertEquals("test-client", membership.clientId)
        assertEquals(MembershipStatus.ACTIVE, membership.status)

        // Verify in members list
        val members = repository.getGroupMembers(group.id).getOrNull()!!
        assertEquals(1, members.size)

        println("✅ FakeGroupRepository: Join group works")
    }

    @Test
    fun `FakeGroupRepository - duplicate join prevented`() = runBlocking {
        val repository = FakeGroupRepository()

        // Try to join group that user is already in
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

        // Try to join full group
        val joinResult = repository.joinGroup(
            clientId = "test-client-new",
            invitationCode = "FULL01" // This group is at capacity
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

        // Client leaves
        val leaveResult = repository.leaveGroup(membership.id)
        assertTrue(leaveResult.isSuccess)

        // Verify no longer in active members
        val members = repository.getGroupMembers(group.id).getOrNull()!!
        assertTrue(members.none { it.id == "test-client-leave" })

        // Join again
        val membership2 = repository.joinGroup(
            clientId = "test-client-remove",
            invitationCode = group.invitationCode
        ).getOrNull()!!

        // Trainer removes member
        val removeResult = repository.removeMember(group.id, "test-client-remove")
        assertTrue(removeResult.isSuccess)

        // Verify removed from active members
        val membersAfterRemove = repository.getGroupMembers(group.id).getOrNull()!!
        assertTrue(membersAfterRemove.none { it.id == "test-client-remove" })

        println("✅ FakeGroupRepository: Leave and remove work")
    }

    // =========================================================================
    // COMPREHENSIVE TEST
    // =========================================================================

    @Test
    fun `All Fake Repositories work together`() = runBlocking {
        val trainingRepo = FakeTrainingRepository()
        val userRepo = FakeUserRepository()
        val groupRepo = FakeGroupRepository()

        // Create a complete flow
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
*/
