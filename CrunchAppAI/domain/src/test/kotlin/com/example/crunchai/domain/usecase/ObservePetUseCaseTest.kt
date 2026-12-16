package com.example.crunchai.domain.usecase
import com.example.crunchai.domain.fakes.FakePetRepository
import com.example.crunchai.domain.model.Pet
import com.example.crunchai.domain.model.Species
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
class ObservePetUseCaseTest {
    @Test
    fun `передаёт текущего питомца из репозитория`() = runTest {
        val pet = Pet(id = "pet-1", name = "Рекс", species = Species.DOG)
        val repository = FakePetRepository().apply { saved = pet }
        val result = ObservePetUseCase(repository)().toList()
        assertEquals(listOf(pet), result)
    }
    @Test
    fun `передаёт пустое состояние если питомец ещё не создан`() = runTest {
        val result = ObservePetUseCase(FakePetRepository())().toList()
        assertEquals(listOf(null), result)
    }
}