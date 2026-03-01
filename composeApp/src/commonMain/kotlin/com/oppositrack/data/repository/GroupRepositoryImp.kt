package com.oppositrack.data.repository

import com.oppositrack.core.data.AppCacheManager
import com.oppositrack.core.data.CacheKeys
import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.*
import com.oppositrack.domain.repository.GroupRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Production implementation of GroupRepository using Supabase + AppCacheManager.
 *
 * Cache strategy:
 *  - getGroupsForTrainer / getGroupsForClient: TTL_5MIN, offline-first fallback.
 *  - Write ops: invalidate / evict affected cache entries.
 */
class GroupRepositoryImp(
    private val cache: AppCacheManager
) : GroupRepository {

    private val supabase = SupabaseClientProvider.client
    private val postgrest = supabase.postgrest

    private val groupsSerializer = ListSerializer(TrainerGroup.serializer())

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
        return try {
            val invitationCode = generateInvitationCode()

            val newGroup = TrainerGroupInsert(
                trainerId = trainerId,
                name = name,
                description = description,
                invitationCode = invitationCode,
                maxMembers = maxMembers,
                oppositionTypeId = oppositionTypeId,
                isActive = true
            )

            val groupData = postgrest
                .from("trainer_groups")
                .insert(newGroup) { select() }
                .decodeSingle<TrainerGroupData>()

            // Invalidate trainer's group list so next read fetches fresh data
            cache.invalidate(CacheKeys.groupsByTrainer(trainerId))

            Result.success(groupData.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al crear grupo")
        }
    }

    override suspend fun joinGroup(
        clientId: String,
        invitationCode: String
    ): Result<GroupMembership> {
        return try {
            val groupData = postgrest
                .from("trainer_groups")
                .select {
                    filter {
                        eq("invitation_code", invitationCode)
                        eq("is_active", true)
                    }
                }
                .decodeSingle<TrainerGroupData>()

            val currentMembers = postgrest
                .from("group_memberships")
                .select {
                    filter {
                        eq("group_id", groupData.id)
                        eq("status", "ACTIVE")
                    }
                }
                .decodeList<GroupMembershipData>()

            groupData.maxMembers?.let { max ->
                if (currentMembers.size >= max) {
                    return Result.error(
                        IllegalStateException("Group is full"),
                        "El grupo está completo"
                    )
                }
            }

            val existingMembership = try {
                postgrest
                    .from("group_memberships")
                    .select {
                        filter {
                            eq("group_id", groupData.id)
                            eq("client_id", clientId)
                        }
                    }
                    .decodeSingle<GroupMembershipData>()
            } catch (_: Exception) { null }

            if (existingMembership != null) {
                return Result.error(
                    IllegalStateException("Already a member"),
                    "Ya eres miembro de este grupo"
                )
            }

            val newMembership = GroupMembershipInsert(
                groupId = groupData.id,
                clientId = clientId,
                oppositionTypeId = groupData.oppositionTypeId,
                role = GroupRole.MEMBER.name,
                status = MembershipStatus.ACTIVE.name
            )

            val membershipData = postgrest
                .from("group_memberships")
                .insert(newMembership) { select() }
                .decodeSingle<GroupMembershipData>()

            // Invalidate client's group list
            cache.invalidate(CacheKeys.groupsByClient(clientId))

            Result.success(membershipData.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al unirse al grupo")
        }
    }

    // =========================================================================
    // READ OPERATIONS
    // =========================================================================

    override suspend fun getGroupsForTrainer(trainerId: String): Result<List<TrainerGroup>> {
        val cacheKey = CacheKeys.groupsByTrainer(trainerId)

        // Cache-first
        cache.get(cacheKey, groupsSerializer, CacheKeys.TTL_5MIN)
            ?.let { return Result.success(it) }

        return try {
            val groupsData = postgrest
                .from("trainer_groups")
                .select {
                    filter { eq("trainer_id", trainerId) }
                    order(column = "created_at", order = Order.DESCENDING)
                }
                .decodeList<TrainerGroupData>()

            val groups = groupsData.map { it.toDomain() }
            cache.put(cacheKey, groups, groupsSerializer)
            Result.success(groups)
        } catch (e: Exception) {
            val stale = cache.getStale(cacheKey, groupsSerializer)
            if (stale != null) Result.success(stale)
            else Result.error(e, "Error al cargar grupos del entrenador")
        }
    }

    override suspend fun getGroupsForClient(clientId: String): Result<List<TrainerGroup>> {
        val cacheKey = CacheKeys.groupsByClient(clientId)

        // Cache-first
        cache.get(cacheKey, groupsSerializer, CacheKeys.TTL_5MIN)
            ?.let { return Result.success(it) }

        return try {
            val membershipsData = postgrest
                .from("group_memberships")
                .select {
                    filter {
                        eq("client_id", clientId)
                        eq("status", "ACTIVE")
                    }
                }
                .decodeList<GroupMembershipData>()

            val groupIds = membershipsData.map { it.groupId }
            val groups = if (groupIds.isEmpty()) {
                emptyList()
            } else {
                try {
                    postgrest
                        .from("trainer_groups")
                        .select { filter { isIn("id", groupIds) } }
                        .decodeList<TrainerGroupData>()
                        .map { it.toDomain() }
                } catch (_: Exception) { emptyList() }
            }

            cache.put(cacheKey, groups, groupsSerializer)
            Result.success(groups)
        } catch (e: Exception) {
            val stale = cache.getStale(cacheKey, groupsSerializer)
            if (stale != null) Result.success(stale)
            else Result.error(e, "Error al cargar grupos del cliente")
        }
    }

    override suspend fun getGroupById(groupId: String): Result<TrainerGroup> {
        return try {
            val groupData = postgrest
                .from("trainer_groups")
                .select { filter { eq("id", groupId) } }
                .decodeSingle<TrainerGroupData>()

            Result.success(groupData.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al cargar grupo")
        }
    }

    override suspend fun getGroupByInvitationCode(code: String): Result<TrainerGroup> {
        return try {
            val groupData = postgrest
                .from("trainer_groups")
                .select { filter { eq("invitation_code", code) } }
                .decodeSingle<TrainerGroupData>()

            Result.success(groupData.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Código de invitación no válido")
        }
    }

    override suspend fun getGroupMembers(groupId: String): Result<List<User>> {
        return try {
            val membershipsData = postgrest
                .from("group_memberships")
                .select {
                    filter {
                        eq("group_id", groupId)
                        eq("status", "ACTIVE")
                    }
                    order(column = "joined_at", order = Order.ASCENDING)
                }
                .decodeList<GroupMembershipData>()

            val clientIds = membershipsData.map { it.clientId }
            val members = if (clientIds.isEmpty()) {
                emptyList()
            } else {
                try {
                    val profilesById = postgrest
                        .from("profiles")
                        .select { filter { isIn("id", clientIds) } }
                        .decodeList<ProfileData>()
                        .associateBy { it.id }
                    membershipsData.mapNotNull { membership ->
                        profilesById[membership.clientId]?.toDomain()
                    }
                } catch (_: Exception) { emptyList() }
            }

            Result.success(members)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar miembros del grupo")
        }
    }

    // =========================================================================
    // UPDATE OPERATIONS
    // =========================================================================

    override suspend fun updateGroup(
        groupId: String,
        name: String?,
        description: String?,
        maxMembers: Int?,
        isActive: Boolean?,
        oppositionTypeId: String?,
        clearOpposition: Boolean
    ): Result<TrainerGroup> {
        return try {
            val current = when (val currentResult = getGroupById(groupId)) {
                is Result.Success -> currentResult.data
                is Result.Error -> return Result.error(
                    Exception(currentResult.message),
                    "Error al obtener grupo actual"
                )
            }

            val resolvedOppositionId = when {
                clearOpposition -> null
                oppositionTypeId != null -> oppositionTypeId
                else -> current.oppositionTypeId
            }

            val updateDto = TrainerGroupUpdate(
                name = name ?: current.name,
                description = description ?: current.description,
                maxMembers = maxMembers ?: current.maxMembers,
                isActive = isActive ?: current.isActive,
                oppositionTypeId = resolvedOppositionId,
                updatedAt = Clock.System.now().toString()
            )

            val updatedGroup = postgrest
                .from("trainer_groups")
                .update(updateDto) {
                    filter { eq("id", groupId) }
                    select()
                }
                .decodeSingle<TrainerGroupData>()

            // Evict trainer group lists from L1 (L2 expires naturally)
            cache.evictByPrefix("groups_trainer_")

            Result.success(updatedGroup.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar grupo")
        }
    }

    // =========================================================================
    // DELETE OPERATIONS
    // =========================================================================

    override suspend fun deleteGroup(groupId: String): Result<Unit> {
        return try {
            postgrest
                .from("trainer_groups")
                .delete { filter { eq("id", groupId) } }

            // Evict trainer group lists from L1 (L2 expires naturally)
            cache.evictByPrefix("groups_trainer_")

            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al eliminar grupo")
        }
    }

    override suspend fun leaveGroup(membershipId: String): Result<Unit> {
        return try {
            val updates = mapOf(
                "status" to "INACTIVE",
                "left_at" to Clock.System.now().toString()
            )

            postgrest
                .from("group_memberships")
                .update(updates) { filter { eq("id", membershipId) } }

            // Evict client group lists from L1 (L2 expires naturally)
            cache.evictByPrefix("groups_client_")

            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al salir del grupo")
        }
    }

    override suspend fun removeMember(
        groupId: String,
        clientId: String
    ): Result<Unit> {
        return try {
            val updates = mapOf(
                "status" to "REMOVED",
                "left_at" to Clock.System.now().toString()
            )

            postgrest
                .from("group_memberships")
                .update(updates) {
                    filter {
                        eq("group_id", groupId)
                        eq("client_id", clientId)
                    }
                }

            // Invalidate this client's group list (we know the clientId)
            cache.invalidate(CacheKeys.groupsByClient(clientId))

            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al expulsar miembro")
        }
    }

    override suspend fun addMemberToGroup(
        groupId: String,
        clientId: String
    ): Result<GroupMembership> {
        return try {
            val groupData = postgrest
                .from("trainer_groups")
                .select {
                    filter {
                        eq("id", groupId)
                        eq("is_active", true)
                    }
                }
                .decodeSingle<TrainerGroupData>()

            val currentMembers = postgrest
                .from("group_memberships")
                .select {
                    filter {
                        eq("group_id", groupId)
                        eq("status", "ACTIVE")
                    }
                }
                .decodeList<GroupMembershipData>()

            groupData.maxMembers?.let { max ->
                if (currentMembers.size >= max) {
                    return Result.error(
                        IllegalStateException("Group is full"),
                        "El grupo está completo"
                    )
                }
            }

            val existingMembership = try {
                postgrest
                    .from("group_memberships")
                    .select {
                        filter {
                            eq("group_id", groupId)
                            eq("client_id", clientId)
                        }
                    }
                    .decodeSingle<GroupMembershipData>()
            } catch (_: Exception) { null }

            if (existingMembership != null) {
                return Result.error(
                    IllegalStateException("Already a member"),
                    "El cliente ya es miembro de este grupo"
                )
            }

            val newMembership = GroupMembershipInsert(
                groupId = groupId,
                clientId = clientId,
                oppositionTypeId = groupData.oppositionTypeId,
                role = GroupRole.MEMBER.name,
                status = MembershipStatus.ACTIVE.name
            )

            val membershipData = postgrest
                .from("group_memberships")
                .insert(newMembership) { select() }
                .decodeSingle<GroupMembershipData>()

            // Invalidate this client's group list
            cache.invalidate(CacheKeys.groupsByClient(clientId))

            Result.success(membershipData.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al añadir miembro al grupo")
        }
    }

    // =========================================================================
    // HELPER FUNCTIONS
    // =========================================================================

    private fun generateInvitationCode(): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    // =========================================================================
    // PRIVATE DATA CLASSES (Supabase DTOs)
    // =========================================================================

    @Serializable
    private data class TrainerGroupData(
        @SerialName("id") val id: String,
        @SerialName("trainer_id") val trainerId: String,
        @SerialName("name") val name: String,
        @SerialName("description") val description: String? = null,
        @SerialName("invitation_code") val invitationCode: String,
        @SerialName("max_members") val maxMembers: Int? = null,
        @SerialName("opposition_type_id") val oppositionTypeId: String? = null,
        @SerialName("is_active") val isActive: Boolean = true,
        @SerialName("created_at") val createdAt: String,
        @SerialName("updated_at") val updatedAt: String
    ) {
        fun toDomain(): TrainerGroup = TrainerGroup(
            id = id,
            trainerId = trainerId,
            name = name,
            description = description,
            invitationCode = invitationCode,
            maxMembers = maxMembers,
            oppositionTypeId = oppositionTypeId,
            isActive = isActive,
            createdAt = Instant.parse(createdAt),
            updatedAt = Instant.parse(updatedAt)
        )
    }

    @Serializable
    private data class TrainerGroupInsert(
        @SerialName("trainer_id") val trainerId: String,
        @SerialName("name") val name: String,
        @SerialName("description") val description: String?,
        @SerialName("invitation_code") val invitationCode: String,
        @SerialName("max_members") val maxMembers: Int?,
        @SerialName("opposition_type_id") val oppositionTypeId: String?,
        @SerialName("is_active") val isActive: Boolean
    )

    @Serializable
    private data class TrainerGroupUpdate(
        @SerialName("name") val name: String,
        @SerialName("description") val description: String?,
        @SerialName("max_members") val maxMembers: Int?,
        @SerialName("is_active") val isActive: Boolean,
        @SerialName("opposition_type_id") val oppositionTypeId: String?,
        @SerialName("updated_at") val updatedAt: String
    )

    @Serializable
    private data class GroupMembershipData(
        @SerialName("id") val id: String,
        @SerialName("group_id") val groupId: String,
        @SerialName("client_id") val clientId: String,
        @SerialName("opposition_type_id") val oppositionTypeId: String? = null,
        @SerialName("role") val role: String,
        @SerialName("status") val status: String,
        @SerialName("joined_at") val joinedAt: String,
        @SerialName("left_at") val leftAt: String? = null
    ) {
        fun toDomain(): GroupMembership = GroupMembership(
            id = id,
            groupId = groupId,
            clientId = clientId,
            oppositionTypeId = oppositionTypeId,
            role = GroupRole.valueOf(role),
            status = MembershipStatus.valueOf(status),
            joinedAt = Instant.parse(joinedAt),
            leftAt = leftAt?.let { Instant.parse(it) }
        )
    }

    @Serializable
    private data class GroupMembershipInsert(
        @SerialName("group_id") val groupId: String,
        @SerialName("client_id") val clientId: String,
        @SerialName("opposition_type_id") val oppositionTypeId: String?,
        @SerialName("role") val role: String,
        @SerialName("status") val status: String
    )

    @Serializable
    private data class ProfileData(
        @SerialName("id") val id: String,
        @SerialName("email") val email: String,
        @SerialName("name") val fullName: String? = null,
        @SerialName("role") val role: String,
        @SerialName("subscription_type") val subscriptionType: String,
        @SerialName("profile_image_url") val profileImageUrl: String? = null,
        @SerialName("phone_number") val phoneNumber: String? = null,
        @SerialName("created_at") val createdAt: String,
        @SerialName("updated_at") val updatedAt: String,
        @SerialName("subscription_expires_at") val subscriptionExpiresAt: String? = null
    ) {
        fun toDomain(): User = User(
            id = id,
            email = email,
            name = fullName ?: "Usuario",
            role = UserRole.valueOf(role),
            subscriptionType = SubscriptionType.valueOf(subscriptionType),
            profileImageUrl = profileImageUrl,
            phoneNumber = phoneNumber,
            createdAt = Instant.parse(createdAt),
            updatedAt = Instant.parse(updatedAt),
            subscriptionExpiresAt = subscriptionExpiresAt?.let { Instant.parse(it) }
        )
    }
}
