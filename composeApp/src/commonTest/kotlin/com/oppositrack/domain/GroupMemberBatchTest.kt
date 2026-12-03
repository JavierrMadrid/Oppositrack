package com.oppositrack.domain

import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.usecase.group.GetGroupMemberCountsUseCase
import com.oppositrack.domain.usecase.trainer.GetTrainerClientsUseCase
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tests de las cargas batch de grupos: miembros por grupo, conteos y el caso de
 * uso de clientes del entrenador, que ya no hace una consulta por grupo.
 */
class GroupMemberBatchTest {

    private val groupRepository = FakeGroupRepository()
    private val userRepository = FakeUserRepository()

    @Test
    fun `getGroupMemberCounts returns a count per group and zero for empty groups`() = runBlocking {
        val counts = groupRepository.getGroupMemberCounts(
            listOf("fake-group-1", "fake-group-2", "missing-group")
        ).getOrNull()!!

        assertEquals(1, counts["fake-group-1"])
        assertEquals(1, counts["fake-group-2"])
        assertEquals(0, counts["missing-group"])
        assertEquals(3, counts.size)
    }

    @Test
    fun `getGroupMembersForGroups returns every requested group, including empty ones`() = runBlocking {
        val members = groupRepository.getGroupMembersForGroups(
            listOf("fake-group-1", "fake-group-2", "missing-group")
        ).getOrNull()!!

        assertEquals(listOf("fake-client-1"), members.getValue("fake-group-1").map { it.id })
        assertEquals(listOf("fake-client-2"), members.getValue("fake-group-2").map { it.id })
        assertTrue(members.getValue("missing-group").isEmpty())
    }

    @Test
    fun `empty group list short-circuits to an empty map`() = runBlocking {
        assertTrue(groupRepository.getGroupMembersForGroups(emptyList()).getOrNull()!!.isEmpty())
        assertTrue(groupRepository.getGroupMemberCounts(emptyList()).getOrNull()!!.isEmpty())
    }

    @Test
    fun `GetGroupMemberCountsUseCase trims and deduplicates ids`() = runBlocking {
        val useCase = GetGroupMemberCountsUseCase(groupRepository)

        val counts = useCase(listOf(" fake-group-1 ", "fake-group-1", "")).getOrNull()!!

        assertEquals(mapOf("fake-group-1" to 1), counts)
        assertTrue(useCase(emptyList()).getOrNull()!!.isEmpty())
    }

    @Test
    fun `GetTrainerClientsUseCase combines direct clients and group members without duplicates`() = runBlocking {
        val useCase = GetTrainerClientsUseCase(userRepository, groupRepository)

        val clients = useCase("fake-trainer-1").getOrNull()!!

        assertEquals(2, clients.size)
        assertEquals(
            setOf("fake-client-1", "fake-client-2"),
            clients.map { it.id }.toSet()
        )
        assertEquals(clients.sortedBy { it.name }.map { it.id }, clients.map { it.id })
    }
}
