package com.crunchai.presentation.pet

import com.example.crunchai.domain.common.DomainError
import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.Pet
import com.example.crunchai.domain.model.Species
import com.example.crunchai.domain.repository.PetRepository
import com.example.crunchai.domain.usecase.ObservePetUseCase
import com.example.crunchai.domain.usecase.SavePetProfileUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PetProfileViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial pet from flow populates fields once and ignores subsequent emissions`() =
        runTest(dispatcher) {
            val petFlow = MutableStateFlow<Pet?>(null)
            val viewModel = createViewModel(FakePetRepository(petFlow))

            petFlow.value =
                Pet(
                    id = "pet-42",
                    name = "Барсик",
                    species = Species.CAT,
                    ageMonths = 24,
                    weightKg = 4.5,
                    bodyScore = 5,
                )
            advanceUntilIdle()

            val firstUi = viewModel.state.value
            assertEquals("pet-42", firstUi.petId)
            assertEquals("Барсик", firstUi.name)
            assertEquals(Species.CAT, firstUi.species)
            assertEquals("2", firstUi.ageYearsInput)
            assertEquals("4.5", firstUi.weightKgInput)
            assertEquals(5, firstUi.bodyScore)

            // Повторное обновление из БД не должно перезатирать текущие правки пользователя
            petFlow.value =
                Pet(
                    id = "pet-42",
                    name = "Другое имя",
                    species = Species.DOG,
                    ageMonths = 60,
                    weightKg = 10.0,
                    bodyScore = 7,
                )
            advanceUntilIdle()

            assertEquals("Барсик", viewModel.state.value.name)
            assertEquals(Species.CAT, viewModel.state.value.species)
        }

    @Test
    fun `bodyScore toggle sets and clears score when clicked again`() {
        val viewModel = createViewModel()

        viewModel.onBodyScoreChange(4)
        assertEquals(4, viewModel.state.value.bodyScore)

        viewModel.onBodyScoreChange(4)
        assertNull(viewModel.state.value.bodyScore)
    }

    @Test
    fun `invalid age and weight inputs set fieldErrors without saving`() =
        runTest(dispatcher) {
            val repo = FakePetRepository(MutableStateFlow(null))
            val viewModel = createViewModel(repo)

            viewModel.onNameChange("Рекс")
            viewModel.onSpeciesChange(Species.DOG)
            viewModel.onAgeChange("abc")
            viewModel.onWeightChange("xyz")

            viewModel.save()
            advanceUntilIdle()

            val errors = viewModel.state.value.fieldErrors
            assertEquals("Введите возраст числом (например, 3 или 1.5)", errors["ageMonths"])
            assertEquals("Введите вес числом (например, 18.4)", errors["weightKg"])
            assertNull(repo.lastSavedPet)
            assertFalse(viewModel.state.value.saveSuccess)
        }

    @Test
    fun `use case validation error surfaces in fieldErrors`() =
        runTest(dispatcher) {
            val repo = FakePetRepository(MutableStateFlow(null))
            val viewModel = createViewModel(repo)

            // Пустое имя пройдёт UI-проверку, но вернёт DomainError.Validation("name", ...) из SavePetProfileUseCase
            viewModel.onNameChange("   ")
            viewModel.onSpeciesChange(Species.CAT)
            viewModel.save()
            advanceUntilIdle()

            assertTrue(viewModel.state.value.fieldErrors.containsKey("name"))
            assertNull(repo.lastSavedPet)
        }

    @Test
    fun `valid save converts age years to months trims name and sets saveSuccess`() =
        runTest(dispatcher) {
            val repo = FakePetRepository(MutableStateFlow(null))
            val viewModel = createViewModel(repo)

            viewModel.onNameChange("  Шарик  ")
            viewModel.onSpeciesChange(Species.DOG)
            viewModel.onAgeChange("1,5")
            viewModel.onWeightChange("12,4")
            viewModel.onBodyScoreChange(5)

            viewModel.save()
            advanceUntilIdle()

            val ui = viewModel.state.value
            assertFalse(ui.isSaving)
            assertFalse(ui.isOffline)
            assertNull(ui.serverError)
            assertTrue(ui.saveSuccess)
            assertNotNull(ui.petId)

            val saved = repo.lastSavedPet
            assertNotNull(saved)
            assertEquals("Шарик", saved?.name)
            assertEquals(Species.DOG, saved?.species)
            assertEquals(18, saved?.ageMonths)
            assertEquals(12.4, saved?.weightKg)
            assertEquals(5, saved?.bodyScore)
        }

    @Test
    fun `offline and server errors update ui state appropriately`() =
        runTest(dispatcher) {
            val offlineRepo =
                FakePetRepository(
                    flow = MutableStateFlow(null),
                    onSavePet = { DomainResult.Failure(DomainError.Offline) },
                )
            val offlineVm = createViewModel(offlineRepo)
            offlineVm.onNameChange("Мурка")
            offlineVm.onSpeciesChange(Species.CAT)
            offlineVm.save()
            advanceUntilIdle()

            assertTrue(offlineVm.state.value.isOffline)
            assertFalse(offlineVm.state.value.saveSuccess)
            assertNull(offlineVm.state.value.serverError)

            val serverRepo =
                FakePetRepository(
                    flow = MutableStateFlow(null),
                    onSavePet = { DomainResult.Failure(DomainError.Server("500")) },
                )
            val serverVm = createViewModel(serverRepo)
            serverVm.onNameChange("Мурка")
            serverVm.onSpeciesChange(Species.CAT)
            serverVm.save()
            advanceUntilIdle()

            assertFalse(serverVm.state.value.isOffline)
            assertNotNull(serverVm.state.value.serverError)
            assertFalse(serverVm.state.value.saveSuccess)
        }

    private fun createViewModel(
        repo: FakePetRepository = FakePetRepository(MutableStateFlow(null)),
    ): PetProfileViewModel =
        PetProfileViewModel(
            observePet = ObservePetUseCase(repo),
            savePetProfile = SavePetProfileUseCase(repo),
        )

    private class FakePetRepository(
        private val flow: Flow<Pet?>,
        private val onSavePet: suspend (Pet) -> DomainResult<Unit> = { DomainResult.Success(Unit) },
    ) : PetRepository {
        var lastSavedPet: Pet? = null
            private set

        override fun observePet(): Flow<Pet?> = flow

        override suspend fun savePet(pet: Pet): DomainResult<Unit> {
            lastSavedPet = pet
            return onSavePet(pet)
        }
    }
}