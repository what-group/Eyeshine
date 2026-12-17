package app.eyeshine.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** One room check ("sweep"). JSON columns hold the serialisable models. */
@Entity(tableName = "sweeps")
data class SweepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endedAt: Long? = null,
    val roomType: String,
    val placeLabel: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val checksJson: String = "{}",
    val radioJson: String? = null,
    val manualJson: String = "[]",
    val pdfPath: String? = null,
)

@Entity(
    tableName = "findings",
    foreignKeys = [
        ForeignKey(entity = SweepEntity::class, parentColumns = ["id"], childColumns = ["sweepId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("sweepId"), Index(value = ["sweepId", "findingKey"], unique = true)],
)
data class FindingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sweepId: Long,
    val findingKey: String,
    val createdAt: Long,
    val kind: String,
    val level: String,
    val findingJson: String,
    val explanation: String? = null,
    val explanationSource: String? = null,
    val dismissed: Boolean = false,
)

@Entity(
    tableName = "unplug_tests",
    foreignKeys = [
        ForeignKey(entity = SweepEntity::class, parentColumns = ["id"], childColumns = ["sweepId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("sweepId")],
)
data class UnplugEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sweepId: Long,
    val objectName: String,
    val startedAt: Long,
    val resultJson: String,
    val beforeJson: String,
    val afterJson: String,
)

data class SweepWithCount(
    @Embedded val sweep: SweepEntity,
    val flagCount: Int,
)

@Dao
interface SweepDao {
    @Insert
    suspend fun insertSweep(s: SweepEntity): Long

    @Update
    suspend fun updateSweep(s: SweepEntity)

    @Query("SELECT * FROM sweeps WHERE id = :id")
    suspend fun sweep(id: Long): SweepEntity?

    @Query(
        "SELECT s.*, (SELECT COUNT(*) FROM findings f WHERE f.sweepId = s.id AND f.level = 'LOOK_CLOSER' AND f.dismissed = 0) " +
            "AS flagCount FROM sweeps s ORDER BY s.startedAt DESC",
    )
    fun observeSweeps(): Flow<List<SweepWithCount>>

    @Query("DELETE FROM sweeps WHERE id = :id")
    suspend fun deleteSweep(id: Long)

    @Insert
    suspend fun insertFinding(f: FindingEntity): Long

    @Update
    suspend fun updateFinding(f: FindingEntity)

    @Query("SELECT * FROM findings WHERE sweepId = :sweepId AND findingKey = :key LIMIT 1")
    suspend fun findingByKey(sweepId: Long, key: String): FindingEntity?

    @Query("SELECT * FROM findings WHERE sweepId = :sweepId ORDER BY createdAt")
    fun observeFindings(sweepId: Long): Flow<List<FindingEntity>>

    @Query("SELECT * FROM findings WHERE sweepId = :sweepId ORDER BY createdAt")
    suspend fun findings(sweepId: Long): List<FindingEntity>

    @Query("UPDATE findings SET explanation = :text, explanationSource = :source WHERE id = :id")
    suspend fun setExplanation(id: Long, text: String, source: String)

    @Query("UPDATE findings SET dismissed = :dismissed WHERE id = :id")
    suspend fun setDismissed(id: Long, dismissed: Boolean)

    @Insert
    suspend fun insertUnplug(u: UnplugEntity): Long

    @Query("SELECT * FROM unplug_tests WHERE sweepId = :sweepId ORDER BY startedAt")
    suspend fun unplugTests(sweepId: Long): List<UnplugEntity>
}

@Database(
    entities = [SweepEntity::class, FindingEntity::class, UnplugEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class EyeshineDatabase : RoomDatabase() {
    abstract fun sweeps(): SweepDao

    companion object {
        fun build(context: Context): EyeshineDatabase =
            Room.databaseBuilder(context, EyeshineDatabase::class.java, "eyeshine.db").build()
    }
}
