package com.bilanciafit.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import com.bilanciafit.engine.ImpedanceMapping
import com.bilanciafit.engine.Person
import com.bilanciafit.engine.Sex
import com.bilanciafit.engine.WeightMapping
import com.bilanciafit.engine.WeightUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

@Serializable
@Entity(tableName = "profiles")
data class Profile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sex: String = "M",
    val birthDate: String,
    val heightCm: Double,
    val goalKg: Double? = null,
    val athlete: Boolean = false,
    val baby: Boolean = false,
    val parentId: Long? = null,
    val avatar: Int = 0,
) {
    fun person() = Person(
        heightCm = heightCm,
        birthDate = runCatching { LocalDate.parse(birthDate) }.getOrDefault(LocalDate.of(1990, 1, 1)),
        sex = if (sex == "F") Sex.FEMALE else Sex.MALE,
        athlete = athlete, baby = baby,
    )
}

@Serializable
@Entity(tableName = "measurements", indices = [Index("profileId"), Index("timeMs")])
data class Measurement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val timeMs: Long,
    val weightKg: Double,
    val impedance: Int? = null,
    val scaleFatPct: Double? = null,
    val source: String = "ble",
    val note: String? = null,
)

@Dao
interface BilanciaDao {
    @Query("SELECT * FROM profiles ORDER BY baby, id") fun profiles(): Flow<List<Profile>>
    @Query("SELECT * FROM profiles ORDER BY baby, id") suspend fun allProfiles(): List<Profile>
    @Insert suspend fun insert(p: Profile): Long
    @Update suspend fun update(p: Profile)
    @Delete suspend fun delete(p: Profile)

    @Query("SELECT * FROM measurements WHERE profileId = :pid ORDER BY timeMs") fun measurements(pid: Long): Flow<List<Measurement>>
    @Query("SELECT * FROM measurements ORDER BY timeMs") suspend fun allMeasurements(): List<Measurement>
    @Query("SELECT * FROM measurements WHERE profileId = :pid ORDER BY timeMs DESC LIMIT 1") suspend fun last(pid: Long): Measurement?
    @Query("SELECT MAX(timeMs) FROM measurements") fun lastTime(): Flow<Long?>
    @Insert suspend fun insert(m: Measurement): Long
    @Update suspend fun update(m: Measurement)
    @Delete suspend fun delete(m: Measurement)
    @Query("DELETE FROM measurements WHERE profileId = :pid") suspend fun deleteMeasurementsOf(pid: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putProfiles(p: List<Profile>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putMeasurements(m: List<Measurement>)
    @Query("DELETE FROM profiles") suspend fun clearProfiles()
    @Query("DELETE FROM measurements") suspend fun clearMeasurements()

    @Transaction
    suspend fun replaceAll(p: List<Profile>, m: List<Measurement>) {
        clearMeasurements(); clearProfiles(); putProfiles(p); putMeasurements(m)
    }
}

@Database(entities = [Profile::class, Measurement::class], version = 1, exportSchema = true)
abstract class BilanciaDb : RoomDatabase() {
    abstract fun dao(): BilanciaDao

    companion object {
        fun build(ctx: Context) = Room.databaseBuilder(ctx, BilanciaDb::class.java, "bilancia.db").build()
    }
}

@Serializable
data class Backup(val version: Int = 1, val profiles: List<Profile>, val measurements: List<Measurement>)

val backupJson = Json { ignoreUnknownKeys = true; prettyPrint = false; encodeDefaults = true }

/* ---------------- settings ---------------- */

private val Context.store: DataStore<Preferences> by preferencesDataStore("settings")

data class AppSettings(
    val unit: WeightUnit = WeightUnit.KG,
    val useImpedance: Boolean = true,
    val autoUser: Boolean = true,
    val activeProfile: Long = 0,
    val deviceAddress: String? = null,
    val deviceName: String? = null,
    val weightMapping: WeightMapping? = null,
    val impedanceMapping: ImpedanceMapping? = null,
    val reminder1: Int = -1,
    val reminder2: Int = -1,
    val theme: Int = 0,
)

@Serializable private data class WM(val s: String, val o: Int, val le: Boolean, val d: Int, val l: Int)
@Serializable private data class ZM(val o: Int, val le: Boolean)

class SettingsStore(private val ctx: Context) {
    private object K {
        val unit = stringPreferencesKey("unit")
        val useZ = booleanPreferencesKey("useZ")
        val auto = booleanPreferencesKey("autoUser")
        val active = longPreferencesKey("active")
        val addr = stringPreferencesKey("addr")
        val name = stringPreferencesKey("devName")
        val wm = stringPreferencesKey("wm")
        val zm = stringPreferencesKey("zm")
        val r1 = intPreferencesKey("r1")
        val r2 = intPreferencesKey("r2")
        val theme = intPreferencesKey("theme")
    }

    val flow: Flow<AppSettings> = ctx.store.data.map { p ->
        AppSettings(
            unit = runCatching { WeightUnit.valueOf(p[K.unit] ?: "KG") }.getOrDefault(WeightUnit.KG),
            useImpedance = p[K.useZ] ?: true,
            autoUser = p[K.auto] ?: true,
            activeProfile = p[K.active] ?: 0,
            deviceAddress = p[K.addr],
            deviceName = p[K.name],
            weightMapping = p[K.wm]?.let { s -> runCatching { backupJson.decodeFromString<WM>(s) }.getOrNull()?.let { WeightMapping(it.s, it.o, it.le, it.d, it.l) } },
            impedanceMapping = p[K.zm]?.let { s -> runCatching { backupJson.decodeFromString<ZM>(s) }.getOrNull()?.let { ImpedanceMapping(it.o, it.le) } },
            reminder1 = p[K.r1] ?: -1,
            reminder2 = p[K.r2] ?: -1,
            theme = p[K.theme] ?: 0,
        )
    }

    suspend fun current() = flow.first()
    suspend fun setUnit(u: WeightUnit) = ctx.store.edit { it[K.unit] = u.name }
    suspend fun setUseImpedance(v: Boolean) = ctx.store.edit { it[K.useZ] = v }
    suspend fun setAutoUser(v: Boolean) = ctx.store.edit { it[K.auto] = v }
    suspend fun setActive(id: Long) = ctx.store.edit { it[K.active] = id }
    suspend fun setTheme(v: Int) = ctx.store.edit { it[K.theme] = v }
    suspend fun setReminders(r1: Int, r2: Int) = ctx.store.edit { it[K.r1] = r1; it[K.r2] = r2 }
    suspend fun setDevice(address: String?, name: String?) = ctx.store.edit {
        if (address == null) { it.remove(K.addr); it.remove(K.name) } else { it[K.addr] = address; it[K.name] = name ?: address }
    }
    suspend fun setWeightMapping(m: WeightMapping?) = ctx.store.edit {
        if (m == null) it.remove(K.wm) else it[K.wm] = backupJson.encodeToString(WM(m.source, m.offset, m.littleEndian, m.divisor, m.length))
    }
    suspend fun setImpedanceMapping(m: ImpedanceMapping?) = ctx.store.edit {
        if (m == null) it.remove(K.zm) else it[K.zm] = backupJson.encodeToString(ZM(m.offset, m.littleEndian))
    }
}
