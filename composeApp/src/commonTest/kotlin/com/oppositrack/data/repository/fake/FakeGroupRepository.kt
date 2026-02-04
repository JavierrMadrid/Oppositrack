package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.*
import com.oppositrack.domain.repository.GroupRepository
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Fake implementation of GroupRepository for testing
 * No database connection required - all data stored in memory
 */
class FakeGroupRepository : GroupRepository {

    // In-memory storage
    private val groups = mutableListOf<TrainerGroup>()
    private val memberships = mutableListOf<GroupMembership>()

    // Auto-increment ID generator
    private var nextGroupId = 1
    private var nextMembershipId = 1

    // For testing invitation codes
    private val generatedCodes = mutableSetOf<String>()

    init {
        setupSampleData()
    }

    // =========================================================================
    // CREATE OPERATIONS
    // =========================================================================

    override suspend fun createGroup(
        trainerId: String,
        name: String,
        description: String?,
        maxMembers: Int?,
        oppositionTypeId: String?
    ): Result<TrainerGroup> {
        val invitationCode = generateUniqueInvitationCode()
        val now = Clock.System.now()

        val newGroup = TrainerGroup(
            id = generateGroupId(),
            trainerId = trainerId,
            name = name,
            description = description,
            invitationCode = invitationCode,
            maxMembers = maxMembers,
            oppositionTypeId = oppositionTypeId,
            isActive = true,
            createdAt = now,
            updatedAt = now
        )

        groups.add(newGroup)
        return Result.success(newGroup)
    }

    override suspend fun joinGroup(
        clientId: String,
        invitationCode: String
    ): Result<GroupMembership> {
        // Find group by invitation code
        val group = groups.find { it.invitationCode == invitationCode && it.isActive }
            ?: return Result.error(
                Exception("Invalid code"),
                "Código de invitación no válido"
            )

        // Check if already a member
        val existingMembership = memberships.find {
            it.groupId == group.id && it.clientId == clientId
        }

        if (existingMembership != null) {
            return Result.error(
                IllegalStateException("Already a member"),
                "Ya eres miembro de este grupo"
            )
        }

        // Check max members limit
        val currentMembers = memberships.count {
            it.groupId == group.id && it.status == MembershipStatus.ACTIVE
        }

        group.maxMembers?.let { max ->
            if (currentMembers >= max) {
                return Result.error(
                    IllegalStateException("Group is full"),
                    "El grupo está completo"
                )
            }
        }

        // Create membership
        val newMembership = GroupMembership(
            id = generateMembershipId(),
            groupId = group.id,
            clientId = clientId,
            oppositionTypeId = group.oppositionTypeId,
            role = GroupRole.MEMBER,
            status = MembershipStatus.ACTIVE,
            joinedAt = Clock.System.now(),
            leftAt = null
        )

        memberships.add(newMembership)
        return Result.success(newMembership)
    }

    // =========================================================================
    // READ OPERATIONS
    // =========================================================================

    override suspend fun getGroupsForTrainer(trainerId: String): Result<List<TrainerGroup>> {
        val trainerGroups = groups
            .filter { it.trainerId == trainerId }
            .sortedByDescending { it.createdAt }

        return Result.success(trainerGroups)
    }

    override suspend fun getGroupsForClient(clientId: String): Result<List<TrainerGroup>> {
        val clientGroupIds = memberships
            .filter { it.clientId == clientId && it.status == MembershipStatus.ACTIVE }
            .map { it.groupId }

        val clientGroups = groups
            .filter { it.id in clientGroupIds }
            .sortedByDescending { it.createdAt }

        return Result.success(clientGroups)
    }

    override suspend fun getGroupById(groupId: String): Result<TrainerGroup> {
        val group = groups.find { it.id == groupId }
        return if (group != null) {
            Result.success(group)
        } else {
            Result.error(Exception("Not found"), "Grupo no encontrado")
        }
    }

    override suspend fun getGroupByInvitationCode(code: String): Result<TrainerGroup> {
        val group = groups.find { it.invitationCode == code }
        return if (group != null) {
            Result.success(group)
        } else {
            Result.error(Exception("Invalid code"), "Código de invitación no válido")
        }
    }

    override suspend fun getGroupMembers(groupId: String): Result<List<User>> {
        // For fake, return simplified user objects
        val activeMemberIds = memberships
            .filter { it.groupId == groupId && it.status == MembershipStatus.ACTIVE }
            .map { it.clientId }

        val members = activeMemberIds.mapIndexed { index, clientId ->
            User(
                id = clientId,
                email = "member$index@test.com",
                name = "Member $index",
                role = UserRole.CLIENT,
                subscriptionType = SubscriptionType.FREE,
                profileImageUrl = null,
                phoneNumber = null,
                createdAt = Clock.System.now(),
                updatedAt = Clock.System.now(),
                subscriptionExpiresAt = null
            )
        }

        return Result.success(members)
    }

    // =========================================================================
    // UPDATE OPERATIONS
    // =========================================================================

    override suspend fun updateGroup(
        groupId: String,
        name: String?,
        description: String?,
        maxMembers: Int?,
        isActive: Boolean?
    ): Result<TrainerGroup> {
        val index = groups.indexOfFirst { it.id == groupId }
        if (index == -1) {
            return Result.error(Exception("Not found"), "Grupo no encontrado")
        }

        val existing = groups[index]
        val updated = existing.copy(
            name = name ?: existing.name,
            description = description ?: existing.description,
            maxMembers = maxMembers ?: existing.maxMembers,
            isActive = isActive ?: existing.isActive,
            updatedAt = Clock.System.now()
        )

        groups[index] = updated
        return Result.success(updated)
    }

    // =========================================================================
    // DELETE OPERATIONS
    // =========================================================================

    override suspend fun deleteGroup(groupId: String): Result<Unit> {
        val removed = groups.removeIf { it.id == groupId }
        if (removed) {
            // Cascade delete memberships
            memberships.removeIf { it.groupId == groupId }
            return Result.success(Unit)
        }
        return Result.error(Exception("Not found"), "Grupo no encontrado")
    }

    override suspend fun leaveGroup(membershipId: String): Result<Unit> {
        val index = memberships.indexOfFirst { it.id == membershipId }
        if (index == -1) {
            return Result.error(Exception("Not found"), "Membresía no encontrada")
        }

        val existing = memberships[index]
        memberships[index] = existing.copy(
            status = MembershipStatus.INACTIVE,
            leftAt = Clock.System.now()
        )

        return Result.success(Unit)
    }

    override suspend fun removeMember(
        groupId: String,
        clientId: String
    ): Result<Unit> {
        val index = memberships.indexOfFirst {
            it.groupId == groupId && it.clientId == clientId
        }

        if (index == -1) {
            return Result.error(Exception("Not found"), "Membresía no encontrada")
        }

        val existing = memberships[index]
        memberships[index] = existing.copy(
            status = MembershipStatus.REMOVED,
            leftAt = Clock.System.now()
        )

        return Result.success(Unit)
    }

    // =========================================================================
    // HELPER FUNCTIONS
    // =========================================================================

    private fun generateUniqueInvitationCode(): String {
        var code: String
        do {
            code = generateInvitationCode()
        } while (code in generatedCodes || groups.any { it.invitationCode == code })

        generatedCodes.add(code)
        return code
    }

    private fun generateInvitationCode(): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        return (1..6)
            .map { chars[Random.nextInt(chars.length)] }
            .joinToString("")
    }

    private fun generateGroupId() = "fake-group-${nextGroupId++}"
    private fun generateMembershipId() = "fake-membership-${nextMembershipId++}"

    // =========================================================================
    // TEST HELPERS
    // =========================================================================

    private fun setupSampleData() {
        val now = Clock.System.now()

        // Create sample group
        val group1 = TrainerGroup(
            id = "fake-group-1",
            trainerId = "fake-trainer-1",
            name = "Police Training Group",
            description = "Training group for police opposition",
            invitationCode = "TEST01",
            maxMembers = 10,
            oppositionTypeId = "fake-opposition-1",
            isActive = true,
            createdAt = now.minus(kotlinx.datetime.DateTimeUnit.DAY, 30),
            updatedAt = now.minus(kotlinx.datetime.DateTimeUnit.DAY, 30)
        )

        groups.add(group1)
        generatedCodes.add("TEST01")

        // Create sample membership
        val membership1 = GroupMembership(
            id = "fake-membership-1",
            groupId = "fake-group-1",
            clientId = "fake-client-1",
            oppositionTypeId = "fake-opposition-1",
            role = GroupRole.MEMBER,
            status = MembershipStatus.ACTIVE,
            joinedAt = now.minus(kotlinx.datetime.DateTimeUnit.DAY, 25),
            leftAt = null
        )

        memberships.add(membership1)

        // Another group (full)
        val group2 = TrainerGroup(
            id = "fake-group-2",
            trainerId = "fake-trainer-1",
            name = "Full Group",
            description = "This group is at capacity",
            invitationCode = "FULL01",
            maxMembers = 1,
            oppositionTypeId = null,
            isActive = true,
            createdAt = now.minus(kotlinx.datetime.DateTimeUnit.DAY, 20),
            updatedAt = now.minus(kotlinx.datetime.DateTimeUnit.DAY, 20)
        )

        groups.add(group2)
        generatedCodes.add("FULL01")

        // Membership making it full
        val membership2 = GroupMembership(
            id = "fake-membership-2",
            groupId = "fake-group-2",
            clientId = "fake-client-2",
            oppositionTypeId = null,
            role = GroupRole.MEMBER,
            status = MembershipStatus.ACTIVE,
            joinedAt = now.minus(kotlinx.datetime.DateTimeUnit.DAY, 19),
            leftAt = null
        )

        memberships.add(membership2)

        // Update counters
        nextGroupId = 3
        nextMembershipId = 3
    }

    fun clear() {
        groups.clear()
        memberships.clear()
        generatedCodes.clear()
        nextGroupId = 1
        nextMembershipId = 1
    }

    fun reset() {
        clear()
        setupSampleData()
    }

    // Additional test helpers
    fun getAllGroups() = groups.toList()
    fun getAllMemberships() = memberships.toList()
    fun getMembershipsForGroup(groupId: String) = memberships.filter { it.groupId == groupId }
    fun getActiveMembersCount(groupId: String) = memberships.count {
        it.groupId == groupId && it.status == MembershipStatus.ACTIVE
    }
}
