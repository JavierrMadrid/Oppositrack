package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.GroupMembership
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.User

/**
 * Repository for trainer groups and memberships
 */
interface GroupRepository {

    /**
     * Create a new trainer group
     */
    suspend fun createGroup(
        trainerId: String,
        name: String,
        description: String?,
        maxMembers: Int?,
        oppositionTypeId: String?
    ): Result<TrainerGroup>

    /**
     * Get groups managed by a trainer
     */
    suspend fun getGroupsForTrainer(trainerId: String): Result<List<TrainerGroup>>

    /**
     * Get groups a client is member of
     */
    suspend fun getGroupsForClient(clientId: String): Result<List<TrainerGroup>>

    /**
     * Get group by ID
     */
    suspend fun getGroupById(groupId: String): Result<TrainerGroup>

    /**
     * Get group by invitation code
     */
    suspend fun getGroupByInvitationCode(code: String): Result<TrainerGroup>

    /**
     * Update group
     */
    suspend fun updateGroup(
        groupId: String,
        name: String? = null,
        description: String? = null,
        maxMembers: Int? = null,
        isActive: Boolean? = null,
        oppositionTypeId: String? = null,
        clearOpposition: Boolean = false
    ): Result<TrainerGroup>

    /**
     * Delete group
     */
    suspend fun deleteGroup(groupId: String): Result<Unit>

    /**
     * Join group with invitation code
     */
    suspend fun joinGroup(clientId: String, invitationCode: String): Result<GroupMembership>

    /**
     * Leave group
     */
    suspend fun leaveGroup(membershipId: String): Result<Unit>

    /**
     * Get members of a group
     */
    suspend fun getGroupMembers(groupId: String): Result<List<User>>

    /**
     * Remove member from group
     */
    suspend fun removeMember(groupId: String, clientId: String): Result<Unit>

    /**
     * Add member to group (trainer action)
     *
     * Unlike joinGroup (which uses invitation code), this method allows
     * the trainer to directly add a client to their group.
     *
     * @param groupId Group ID
     * @param clientId Client ID to add
     * @return Result with created membership or error
     */
    suspend fun addMemberToGroup(groupId: String, clientId: String): Result<GroupMembership>
}
