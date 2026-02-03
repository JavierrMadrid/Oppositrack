package com.oppositrack.data.repository

import com.oppositrack.core.util.Result
import com.oppositrack.data.remote.datasource.OppositionDataSource
import com.oppositrack.data.remote.mapper.toDomain
import com.oppositrack.domain.model.OppositionCategory
import com.oppositrack.domain.model.OppositionType
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.repository.OppositionRepository

/**
 * Implementation of OppositionRepository using Supabase
 */
class OppositionRepositoryImpl(
    private val dataSource: OppositionDataSource
) : OppositionRepository {

    override suspend fun getAllOppositions(): Result<List<OppositionType>> {
        return try {
            val oppositionsDto = dataSource.getAllOppositions()
            val oppositions = oppositionsDto.toDomain()

            // Populate physical tests for each opposition
            val oppositionsWithTests = oppositions.map { opposition ->
                try {
                    val testsDto = dataSource.getPhysicalTestsForOpposition(opposition.id)
                    val tests = testsDto.toDomain()
                    opposition.copy(physicalTests = tests)
                } catch (e: Exception) {
                    // If fetching tests fails, return opposition with empty tests
                    opposition.copy(physicalTests = emptyList())
                }
            }

            Result.success(oppositionsWithTests)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar oposiciones")
        }
    }

    override suspend fun getOppositionById(oppositionId: String): Result<OppositionType> {
        return try {
            val oppositionDto = dataSource.getOppositionById(oppositionId)
            val opposition = oppositionDto.toDomain()

            // Load physical tests for this opposition
            val testsDto = dataSource.getPhysicalTestsForOpposition(oppositionId)
            val tests = testsDto.toDomain()

            Result.success(opposition.copy(physicalTests = tests))
        } catch (e: Exception) {
            Result.error(e, "Error al cargar oposición")
        }
    }

    override suspend fun getOppositionsByCategory(
        category: OppositionCategory
    ): Result<List<OppositionType>> {
        return try {
            val oppositionsDto = dataSource.getOppositionsByCategory(category.name)
            val oppositions = oppositionsDto.toDomain()

            // Populate physical tests for each opposition
            val oppositionsWithTests = oppositions.map { opposition ->
                try {
                    val testsDto = dataSource.getPhysicalTestsForOpposition(opposition.id)
                    val tests = testsDto.toDomain()
                    opposition.copy(physicalTests = tests)
                } catch (e: Exception) {
                    opposition.copy(physicalTests = emptyList())
                }
            }

            Result.success(oppositionsWithTests)
        } catch (e: Exception) {
            Result.error(e, "Error al filtrar oposiciones por categoría")
        }
    }

    override suspend fun getPhysicalTestsForOpposition(
        oppositionId: String
    ): Result<List<PhysicalTest>> {
        return try {
            val testsDto = dataSource.getPhysicalTestsForOpposition(oppositionId)
            val tests = testsDto.toDomain()
            Result.success(tests)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar pruebas físicas")
        }
    }

    override suspend fun getPhysicalTestById(testId: String): Result<PhysicalTest> {
        return try {
            val testDto = dataSource.getPhysicalTestById(testId)
            val test = testDto.toDomain()
            Result.success(test)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar prueba física")
        }
    }

    override suspend fun searchOppositions(query: String): Result<List<OppositionType>> {
        return try {
            if (query.isBlank()) {
                // If query is empty, return all oppositions
                return getAllOppositions()
            }

            val oppositionsDto = dataSource.searchOppositions(query)
            val oppositions = oppositionsDto.toDomain()

            // Populate physical tests for each opposition
            val oppositionsWithTests = oppositions.map { opposition ->
                try {
                    val testsDto = dataSource.getPhysicalTestsForOpposition(opposition.id)
                    val tests = testsDto.toDomain()
                    opposition.copy(physicalTests = tests)
                } catch (e: Exception) {
                    opposition.copy(physicalTests = emptyList())
                }
            }

            Result.success(oppositionsWithTests)
        } catch (e: Exception) {
            Result.error(e, "Error al buscar oposiciones")
        }
    }
}
