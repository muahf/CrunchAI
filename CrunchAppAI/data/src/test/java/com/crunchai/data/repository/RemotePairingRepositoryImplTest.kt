package com.crunchai.data.repository
import com.crunchai.data.remote.api.CrunchApi
import com.crunchai.data.remote.dto.PairConfirmDto
import com.crunchai.data.remote.dto.PairRequestDto
import com.crunchai.data.remote.dto.PairingSessionDto
import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.DeviceRole
import com.example.crunchai.domain.model.PairingSession
import com.example.crunchai.domain.model.PairingStatus
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class RemotePairingRepositoryImplTest {
    private val api = mockk<CrunchApi>()
    private val repository = RemotePairingRepositoryImpl(api)

    @Test
    fun `create key maps the station session`() =
        runBlocking {
            coEvery { api.createPairKey() } returns PairingSessionDto("AB12CD", "2026-12-12T12:00:00Z")
            val result = repository.createKey()
            val session = (result as DomainResult.Success<PairingSession>).value
            assertEquals("AB12CD", session.key)
            assertEquals(DeviceRole.STATION, session.role)
            assertEquals(PairingStatus.WAITING, session.status)
        }

    @Test
    fun `pair trims and uppercases key before sending it`() =
        runBlocking {
            coEvery { api.pairWithStation(PairRequestDto("AB12CD")) } returns PairConfirmDto("connection-1", "Kitchen")
            val result = repository.pair("  ab12cd  ")
            val session = (result as DomainResult.Success<PairingSession>).value
            assertEquals("AB12CD", session.key)
            assertEquals(DeviceRole.OBSERVER, session.role)
            assertEquals(PairingStatus.PAIRED, session.status)
            coVerify(exactly = 1) { api.pairWithStation(PairRequestDto("AB12CD")) }
        }
}
