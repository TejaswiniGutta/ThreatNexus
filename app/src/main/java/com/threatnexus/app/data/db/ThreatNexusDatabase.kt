package com.threatnexus.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.threatnexus.app.data.dao.AccountDao
import com.threatnexus.app.data.dao.AuditLogDao
import com.threatnexus.app.data.dao.HardeningControlDao
import com.threatnexus.app.data.dao.IncidentDao
import com.threatnexus.app.data.dao.IncidentEventDao
import com.threatnexus.app.data.dao.IncidentEvidenceDao
import com.threatnexus.app.data.dao.SessionDao
import com.threatnexus.app.data.dao.NotificationDao
import com.threatnexus.app.data.dao.ProfileDao
import com.threatnexus.app.data.dao.RiskScoreDao
import com.threatnexus.app.data.dao.ScanDao
import com.threatnexus.app.data.dao.ScanFindingDao
import com.threatnexus.app.data.entity.AccountEntity
import com.threatnexus.app.data.entity.AuditLogEntity
import com.threatnexus.app.data.entity.HardeningControlEntity
import com.threatnexus.app.data.entity.IncidentEntity
import com.threatnexus.app.data.entity.IncidentEventEntity
import com.threatnexus.app.data.entity.IncidentEvidenceEntity
import com.threatnexus.app.data.entity.NotificationEntity
import com.threatnexus.app.data.entity.ProfileEntity
import com.threatnexus.app.data.entity.RiskScoreEntity
import com.threatnexus.app.data.entity.ScanEntity
import com.threatnexus.app.data.entity.ScanFindingEntity
import com.threatnexus.app.data.entity.SessionEntity

@Database(
    entities = [
        ProfileEntity::class,
        AccountEntity::class,
        SessionEntity::class,
        IncidentEvidenceEntity::class,
        ScanEntity::class,
        ScanFindingEntity::class,
        IncidentEntity::class,
        IncidentEventEntity::class,
        RiskScoreEntity::class,
        HardeningControlEntity::class,
        NotificationEntity::class,
        AuditLogEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class ThreatNexusDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun accountDao(): AccountDao
    abstract fun sessionDao(): SessionDao
    abstract fun scanDao(): ScanDao
    abstract fun scanFindingDao(): ScanFindingDao
    abstract fun incidentDao(): IncidentDao
    abstract fun incidentEventDao(): IncidentEventDao
    abstract fun incidentEvidenceDao(): IncidentEvidenceDao
    abstract fun riskScoreDao(): RiskScoreDao
    abstract fun hardeningControlDao(): HardeningControlDao
    abstract fun notificationDao(): NotificationDao
    abstract fun auditLogDao(): AuditLogDao

    companion object {
        @Volatile
        private var INSTANCE: ThreatNexusDatabase? = null

        /**
         * Quiz attempts were removed from the product. The table is dropped
         * explicitly so existing installations do not retain orphaned data.
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS quiz_attempts")
            }
        }

        fun get(context: Context): ThreatNexusDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ThreatNexusDatabase::class.java,
                    "threatnexus.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
