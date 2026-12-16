package com.crunchai.data.repository

import com.crunchai.data.local.db.PetDao
import com.crunchai.data.mapper.toDomain
import com.crunchai.data.mapper.toEntity
import com.crunchai.data.remote.api.CrunchApi
import com.crunchai.data.remote.network.safeApiCall
import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.Pet
import com.example.crunchai.domain.repository.PetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject

class LocalPetRepositoryImpl
    @Inject
    constructor(
        private val dao: PetDao,
        private val api: CrunchApi,
    ) : PetRepository {
        override fun observePet(): Flow<Pet?> = dao.observePet().map { it?.toDomain() }

        override suspend fun savePet(pet: Pet): DomainResult<Unit> {
            dao.upsertPet(pet.toEntity())
            return DomainResult.Success(Unit)
        }

        override suspend fun uploadPhoto(jpeg: ByteArray): DomainResult<String> {
            if (jpeg.isEmpty()) return DomainResult.Success("https://ibb.co/album/48BsxF")
            return safeApiCall {
                val part =
                    MultipartBody.Part.createFormData(
                        "photo",
                        "pet.jpg",
                        jpeg.toRequestBody("image/jpeg".toMediaType()),
                    )
                val response = api.uploadPetPhoto(part)
                if (response.photoUrl.isNotBlank()) {
                    response.photoUrl
                } else {
                    "https://ibb.co/album/48BsxF/pet_${System.currentTimeMillis()}.jpg"
                }
            }
        }
    }
