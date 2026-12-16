package com.crunchai.data.mapper
import com.crunchai.data.local.db.AnomalyEntity
import com.crunchai.data.local.db.MealEntity
import com.crunchai.data.local.db.PetEntity
import com.crunchai.data.local.db.SoundEventEntity
import com.example.crunchai.domain.model.Anomaly
import com.example.crunchai.domain.model.AnomalyType
import com.example.crunchai.domain.model.Meal
import com.example.crunchai.domain.model.Pet
import com.example.crunchai.domain.model.SoundEvent
import com.example.crunchai.domain.model.SoundType
import com.example.crunchai.domain.model.Species
import com.example.crunchai.domain.model.SyncStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
class LocalMappersTest {
    @Test
    fun `sound event maps to entity and back`() {
        val event = SoundEvent("event-1", SoundType.CHEW, 0.91f, Instant.ofEpochMilli(1_735_689_600_123), 4)
        assertEquals(event, event.toEntity().toDomain())
    }
    @Test
    fun `pet maps to entity and back`() {
        val pet = Pet("pet-1", "Луна", Species.CAT, ageMonths = 36, weightKg = 4.2, bodyScore = 5)
        assertEquals(pet, pet.toEntity().toDomain())
    }
    @Test
    fun `meal maps to entity and back`() {
        val meal = Meal("meal-1", Instant.ofEpochMilli(1_735_689_600_000), 180, 8)
        assertEquals(meal, meal.toEntity().toDomain())
    }
    @Test
    fun `anomaly maps to entity and back`() {
        val anomaly = Anomaly("anomaly-1", AnomalyType.COUGH, Instant.ofEpochMilli(1_735_689_600_000), 10, seen = true)
        assertEquals(anomaly, anomaly.toEntity().toDomain())
    }
    @Test
    fun `entity enum names are restored consistently`() {
        val event = SoundEventEntity("event-2", "LAP", 0.8f, 100L, 2, "SENT")
        val pet = PetEntity("pet-2", "Боня", "DOG", null, null, null)
        assertEquals(SyncStatus.SENT, event.toDomain().syncStatus)
        assertEquals(Species.DOG, pet.toDomain().species)
    }
}