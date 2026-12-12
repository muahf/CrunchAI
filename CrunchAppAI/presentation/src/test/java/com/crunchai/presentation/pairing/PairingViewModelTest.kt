package com.crunchai.presentation.pairing

import com.example.crunchai.domain.common.DomainError
import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.DeviceRole
import com.example.crunchai.domain.model.PairingSession
import com.example.crunchai.domain.model.PairingStatus
import com.example.crunchai.domain.repository.PairingRepository
import com.example.crunchai.domain.usecase.GeneratePairKeyUseCase
import com.example.crunchai.domain.usecase.PairWithStationUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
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
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class PairingViewModelTest {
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
    fun `setRole STATION generates key and starts countdown`() =
        runTest(dispatcher) {
            val expires = Instant.now().plusSeconds(600)
            val session =
                PairingSession(
                    key = "ABC-123",
                    role = DeviceRole.STATION,
                    status = PairingStatus.WAITING,
                    expiresAt = expires,
                )
            val fakeRepo = FakePairingRepository(createKeyResult = { DomainResult.Success(session) })
            val vm = createViewModel(fakeRepo)

            vm.setRole(DeviceRole.STATION)
            runCurrent()

            val ui = vm.state.value
            assertEquals(DeviceRole.STATION, ui.role)
            assertFalse(ui.isCreatingKey)
            assertEquals("ABC-123", ui.pairKey)
            assertEquals(expires, ui.expiresAt)
            assertEquals(10, ui.remainingMinutes)
            assertFalse(ui.isKeyExpired)

            advanceTimeBy(5.seconds)
            runCurrent()
            assertFalse(vm.state.value.isKeyExpired)
            assertTrue(vm.state.value.remainingMinutes in 1..10)
        }

    @Test
    fun `expired session marks key as expired`() =
        runTest(dispatcher) {
            val expiredAt = Instant.now().minusSeconds(1)
            val session =
                PairingSession(
                    key = "EXP-001",
                    role = DeviceRole.STATION,
                    status = PairingStatus.WAITING,
                    expiresAt = expiredAt,
                )
            val fakeRepo = FakePairingRepository(createKeyResult = { DomainResult.Success(session) })
            val vm = createViewModel(fakeRepo)

            vm.setRole(DeviceRole.STATION)
            advanceUntilIdle()

            assertTrue(vm.state.value.isKeyExpired)
            assertEquals(0, vm.state.value.remainingMinutes)
        }

    @Test
    fun `createNewKey handles offline and server errors`() =
        runTest(dispatcher) {
            val offlineRepo = FakePairingRepository(createKeyResult = { DomainResult.Failure(DomainError.Offline) })
            val offlineVm = createViewModel(offlineRepo)
            offlineVm.createNewKey()
            advanceUntilIdle()
            assertTrue(offlineVm.state.value.isStationOffline)
            assertNull(offlineVm.state.value.stationError)

            val serverRepo =
                FakePairingRepository(
                    createKeyResult = { DomainResult.Failure(DomainError.Server("503")) },
                )
            val serverVm = createViewModel(serverRepo)
            serverVm.createNewKey()
            advanceUntilIdle()
            assertFalse(serverVm.state.value.isStationOffline)
            assertNotNull(serverVm.state.value.stationError)
            assertNotNull(serverVm.state.value.stationErrorDetails)

            serverVm.toggleStationDetails()
            assertTrue(serverVm.state.value.showStationDetails)
        }

    @Test
    fun `onManualKeyChange formats key with dash after 3 alphanumeric chars`() {
        val vm = createViewModel()

        vm.openManualDialog()
        assertTrue(vm.state.value.showManualInputDialog)

        vm.onManualKeyChange("ab1-c2d3e")
        assertEquals("AB1-C2D", vm.state.value.manualKeyInput)

        vm.closeManualDialog()
        assertFalse(vm.state.value.showManualInputDialog)
    }

    @Test
    fun `submitKey with invalid format reopens manual dialog with validation error`() =
        runTest(dispatcher) {
            val vm = createViewModel()

            vm.submitKey("bad")
            advanceUntilIdle()

            val ui = vm.state.value
            assertEquals(ObserverScanState.SCANNING, ui.observerState)
            assertTrue(ui.showManualInputDialog)
            assertNotNull(ui.manualKeyError)
        }

    @Test
    fun `submitKey with valid key pairs successfully`() =
        runTest(dispatcher) {
            var pairedKey: String? = null
            val fakeRepo =
                FakePairingRepository(
                    pairResult = { key ->
                        pairedKey = key
                        DomainResult.Success(
                            PairingSession(
                                key = key,
                                role = DeviceRole.OBSERVER,
                                status = PairingStatus.PAIRED,
                            ),
                        )
                    },
                )
            val vm = createViewModel(fakeRepo)

            vm.submitKey("abc-123")
            advanceUntilIdle()

            assertEquals("ABC-123", pairedKey)
            assertEquals(ObserverScanState.PAIRED, vm.state.value.observerState)
            assertTrue(vm.state.value.pairedSuccess)
        }

    @Test
    fun `submitKey handles not found offline and server error and resets scanner`() =
        runTest(dispatcher) {
            val notFoundVm =
                createViewModel(
                    FakePairingRepository(pairResult = { DomainResult.Failure(DomainError.NotFound) }),
                )
            notFoundVm.submitKey("ABC-123")
            advanceUntilIdle()
            assertEquals(ObserverScanState.NOT_FOUND, notFoundVm.state.value.observerState)

            notFoundVm.resetScanner()
            assertEquals(ObserverScanState.SCANNING, notFoundVm.state.value.observerState)

            val offlineVm =
                createViewModel(
                    FakePairingRepository(pairResult = { DomainResult.Failure(DomainError.Offline) }),
                )
            offlineVm.submitKey("ABC-123")
            advanceUntilIdle()
            assertEquals(ObserverScanState.OFFLINE, offlineVm.state.value.observerState)

            val serverVm =
                createViewModel(
                    FakePairingRepository(pairResult = { DomainResult.Failure(DomainError.Server("down")) }),
                )
            serverVm.submitKey("ABC-123")
            advanceUntilIdle()
            assertEquals(ObserverScanState.SERVER_ERROR, serverVm.state.value.observerState)
            assertNotNull(serverVm.state.value.observerErrorDetails)
            serverVm.toggleObserverDetails()
            assertTrue(serverVm.state.value.showObserverDetails)
        }

    private fun createViewModel(
        repo: PairingRepository = FakePairingRepository(),
    ): PairingViewModel =
        PairingViewModel(
            generatePairKey = GeneratePairKeyUseCase(repo),
            pairWithStation = PairWithStationUseCase(repo),
        )

    private class FakePairingRepository(
        private val createKeyResult: suspend () -> DomainResult<PairingSession> = {
            DomainResult.Failure(DomainError.Unknown(IllegalStateException("not stubbed")))
        },
        private val pairResult: suspend (String) -> DomainResult<PairingSession> = {
            DomainResult.Failure(DomainError.Unknown(IllegalStateException("not stubbed")))
        },
    ) : PairingRepository {
        override suspend fun createKey(): DomainResult<PairingSession> = createKeyResult()

        override suspend fun pair(key: String): DomainResult<PairingSession> = pairResult(key)
    }
}