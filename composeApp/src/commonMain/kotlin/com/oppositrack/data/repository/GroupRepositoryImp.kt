package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.*
import com.oppositrack.domain.repository.GroupRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Implementation of GroupRepository using Supabase
 * Handles trainer groups and client memberships
 */
class GroupRepositoryImp : GroupRepository {

    private val supabase = SupabaseClientProvider.client
    private val postgrest = supabase.postgrest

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
            // Generate unique invitation code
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
                .insert(newGroup) {
                    select()
                }
                .decodeSingle<TrainerGroupData>()

            Result.success(groupData.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al crear grupo")
        }
    }

    override suspend fun joinGroup(
        @Suppress("UNUSED_PARAMETER") clientId: String,
        invitationCode: String
    ): Result<GroupMembership> {
        return try {
            // La lectura directa de trainer_groups está bloqueada por RLS para
            // quien todavía no es miembro. La RPC valida el código, el aforo y
            // los duplicados en el servidor y devuelve solo la membresía creada.
            val membershipData = postgrest.rpc(
                function = "join_group_by_code",
                parameters = buildJsonObject {
                    put("p_invitation_code", invitationCode.uppercase())
                }
            ).decodeAs<GroupMembershipData>()

            Result.success(membershipData.toDomain())
        } catch (e: Exception) {
            val raw = e.message.orEmpty()
            val message = when {
                raw.contains("Ya eres miembro de este grupo") -> "Ya eres miembro de este grupo"
                raw.contains("El grupo está completo") -> "El grupo está completo"
                raw.contains("Código de invitación no válido") -> "Código de invitación no válido"
                else -> "Error al unirse al grupo"
            }
            Result.error(e, message)
        }
    }

    // =========================================================================
    // READ OPERATIONS
    // =========================================================================

    override suspend fun getGroupsForTrainer(trainerId: String): Result<List<TrainerGroup>> {
        return try {
            val groupsData = postgrest
                .from("trainer_groups")
                .select {
                    filter {
                        eq("trainer_id", trainerId)
                    }
                    order(column = "created_at", order = Order.DESCENDING)
                }
                .decodeList<TrainerGroupData>()

            val groups = groupsData.map { it.toDomain() }
            Result.success(groups)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar grupos del entrenador")
        }
    }

    override suspend fun getGroupsForClient(clientId: String): Result<List<TrainerGroup>> {
        return try {
            // Get active memberships
            val membershipsData = postgrest
                .from("group_memberships")
                .select {
                    filter {
                        eq("client_id", clientId)
                        eq("status", "ACTIVE")
                    }
                }
                .decodeList<GroupMembershipData>()

            // Batch-fetch all groups in a single query (1 query instead of N)
            val groupIds = membershipsData.map { it.groupId }
            val groups = if (groupIds.isEmpty()) {
                emptyList()
            } else {
                try {
                    postgrest
                        .from("trainer_groups")
                        .select {
                            filter {
                                isIn("id", groupIds)
                            }
                        }
                        .decodeList<TrainerGroupData>()
                        .map { it.toDomain() }
                } catch (_: Exception) {
                    emptyList()
                }
            }

            Result.success(groups)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar grupos del cliente")
        }
    }

    override suspend fun getGroupById(groupId: String): Result<TrainerGroup> {
        return try {
            val groupData = postgrest
                .from("trainer_groups")
                .select {
                    filter {
                        eq("id", groupId)
                    }
                }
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
                .select {
                    filter {
                        eq("invitation_code", code)
                    }
                }
                .decodeSingle<TrainerGroupData>()

            Result.success(groupData.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Código de invitación no válido")
        }
    }

    override suspend fun getGroupMembers(groupId: String): Result<List<User>> {
        return try {
            // Get active memberships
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

            // Batch-fetch all profiles in a single query (1 query instead of N),
            // preserving the original joined_at order from membershipsData.
            val clientIds = membershipsData.map { it.clientId }
            val members = if (clientIds.isEmpty()) {
                emptyList()
            } else {
                try {
                    val profilesById = postgrest
                        .from("profiles")
                        .select {
                            filter {
                                isIn("id", clientIds)
                            }
                        }
                        .decodeList<ProfileData>()
                        .associateBy { it.id }
                    // Rebuild in joined_at order (same order as membershipsData)
                    membershipsData.mapNotNull { membership ->
                        profilesById[membership.clientId]?.toDomain()
                    }
                } catch (_: Exception) {
                    emptyList()
                }
            }

            Result.success(members)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar miembros del grupo")
        }
    }

    override suspend fun getGroupMembersForGroups(
        groupIds: List<String>
    ): Result<Map<String, List<User>>> {
        if (groupIds.isEmpty()) return Result.success(emptyMap())
        return try {
            // 1 consulta: todas las membresías ACTIVE de los grupos pedidos.
            val membershipsData = postgrest
                .from("group_memberships")
                .select {
                    filter {
                        isIn("group_id", groupIds)
                        eq("status", "ACTIVE")
                    }
                    order(column = "joined_at", order = Order.ASCENDING)
                }
                .decodeList<GroupMembershipData>()

            // Partimos de todos los grupos pedidos para que los vacíos también
            // aparezcan en el mapa.
            val membersByGroup = groupIds
                .associateWith { emptyList<User>() }
                .toMutableMap()

            val clientIds = membershipsData.map { it.clientId }.distinct()
            if (clientIds.isNotEmpty()) {
                // 2 consulta: todos los perfiles implicados.
                val profilesById = try {
                    postgrest
                        .from("profiles")
                        .select {
                            filter {
                                isIn("id", clientIds)
                            }
                        }
                        .decodeList<ProfileData>()
                        .associateBy { it.id }
                } catch (_: Exception) {
                    emptyMap()
                }

                membershipsData.groupBy { it.groupId }.forEach { (groupId, memberships) ->
                    // membershipsData ya viene ordenado por joined_at.
                    membersByGroup[groupId] = memberships.mapNotNull { membership ->
                        profilesById[membership.clientId]?.toDomain()
                    }
                }
            }

            Result.success(membersByGroup)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar miembros de los grupos")
        }
    }

    override suspend fun getGroupMemberCounts(
        groupIds: List<String>
    ): Result<Map<String, Int>> {
        if (groupIds.isEmpty()) return Result.success(emptyMap())
        return try {
            // Consulta ligera: solo la columna group_id de las membresías ACTIVE.
            val rows = postgrest
                .from("group_memberships")
                .select(columns = Columns.list("group_id")) {
                    filter {
                        isIn("group_id", groupIds)
                        eq("status", "ACTIVE")
                    }
                }
                .decodeList<GroupMembershipCountData>()

            val counts = groupIds.associateWith { 0 }.toMutableMap()
            rows.forEach { row ->
                counts[row.groupId] = (counts[row.groupId] ?: 0) + 1
            }

            Result.success(counts)
        } catch (e: Exception) {
            Result.error(e, "Error al contar miembros de los grupos")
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
                    filter {
                        eq("id", groupId)
                    }
                    select()
                }
                .decodeSingle<TrainerGroupData>()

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
                .delete {
                    filter {
                        eq("id", groupId)
                    }
                }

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
                .update(updates) {
                    filter {
                        eq("id", membershipId)
                    }
                }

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
            // Get group to verify existence and check capacity
            val groupData = postgrest
                .from("trainer_groups")
                .select {
                    filter {
                        eq("id", groupId)
                        eq("is_active", true)
                    }
                }
                .decodeSingle<TrainerGroupData>()

            // Check if group has space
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

            // Check if already a member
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
            } catch (_: Exception) {
                null
            }

            if (existingMembership != null) {
                return Result.error(
                    IllegalStateException("Already a member"),
                    "El cliente ya es miembro de este grupo"
                )
            }

            // Create membership
            val newMembership = GroupMembershipInsert(
                groupId = groupId,
                clientId = clientId,
                oppositionTypeId = groupData.oppositionTypeId,
                role = GroupRole.MEMBER.name,
                status = MembershipStatus.ACTIVE.name
            )

            val membershipData = postgrest
                .from("group_memberships")
                .insert(newMembership) {
                    select()
                }
                .decodeSingle<GroupMembershipData>()

            Result.success(membershipData.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al añadir miembro al grupo")
        }
    }

    // =========================================================================
    // HELPER FUNCTIONS
    // =========================================================================

    /**
     * Generates a unique 6-character alphanumeric invitation code
     */
    private fun generateInvitationCode(): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        return (1..6)
            .map { chars[Random.nextInt(chars.length)] }
            .joinToString("")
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
        fun toDomain(): TrainerGroup {
            return TrainerGroup(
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
        fun toDomain(): GroupMembership {
            return GroupMembership(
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
    }

    /**
     * DTO mínimo para el conteo batch: solo trae `group_id`.
     */
    @Serializable
    private data class GroupMembershipCountData(
        @SerialName("group_id") val groupId: String
    )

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
        fun toDomain(): User {
            return User(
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
}
