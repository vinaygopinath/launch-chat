package org.vinaygopinath.launchchat

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import org.vinaygopinath.launchchat.converters.RoomTypeConverter
import org.vinaygopinath.launchchat.daos.ActionDao
import org.vinaygopinath.launchchat.daos.ActivityDao
import org.vinaygopinath.launchchat.daos.ChatAppDao
import org.vinaygopinath.launchchat.daos.DetailedActivityDao
import org.vinaygopinath.launchchat.extensions.addConditionalDataMigration
import org.vinaygopinath.launchchat.models.Action
import org.vinaygopinath.launchchat.models.Activity
import org.vinaygopinath.launchchat.models.ChatApp
import org.vinaygopinath.launchchat.utils.DateUtils

@Database(
    entities = [
        Activity::class,
        Action::class,
        ChatApp::class
    ],
    version = 6,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 3, to = 4)
    ]
)
@TypeConverters(RoomTypeConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun activityDao(): ActivityDao
    abstract fun actionDao(): ActionDao
    abstract fun detailedActivityDao(): DetailedActivityDao
    abstract fun chatAppDao(): ChatAppDao

    companion object {
        private const val VERSION_2 = 2
        private const val VERSION_3 = 3
        private const val VERSION_4 = 4
        private const val VERSION_5 = 5
        private const val VERSION_6 = 6

        private val MIGRATION_2_3 = object : Migration(VERSION_2, VERSION_3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE ${ChatApp.TABLE_NAME} ADD COLUMN icon_uri TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE ${ChatApp.TABLE_NAME} ADD COLUMN phone_number_format TEXT DEFAULT 'with_plus'")
            }
        }

        private val MIGRATION_4_5 = object : Migration(VERSION_4, VERSION_5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE activities SET source = 'CONTACT' WHERE source = 'CONTACT_FILE'")
            }
        }

        // Switches the predefined Telegram app to tg:// links with message support
        private val MIGRATION_5_6 = object : Migration(VERSION_5, VERSION_6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    UPDATE ${ChatApp.TABLE_NAME} SET
                        launch_type = '${ChatApp.LaunchType.BOTH_URL_AND_INTENT.internalName}',
                        intent_package_selection = NULL,
                        phone_number_launch_intent = 'tg://resolve?phone=[phone-number]&text=[message]',
                        phone_number_launch_url = 'https://t.me/+[phone-number]?text=[message]',
                        username_launch_intent = 'tg://resolve?domain=[username]&text=[message]',
                        username_launch_url = 'https://t.me/[username]?text=[message]',
                        phone_number_format = '${ChatApp.PhoneNumberFormat.WITHOUT_PLUS_PREFIX.internalName}'
                    WHERE is_predefined = 1 AND name = '${ChatApp.PREDEFINED_CHAT_APP_TELEGRAM_NAME}'
                    """.trimIndent()
                )
            }
        }

        fun buildDatabase(context: Context, dateUtils: DateUtils): AppDatabase {
            return Room.databaseBuilder(
                context,
                AppDatabase::class.java,
                "launch-chat"
            )
                .addMigrations(MIGRATION_2_3, MIGRATION_4_5, MIGRATION_5_6)
                .build()
                .addConditionalDataMigration(
                    condition = { it.chatAppDao().getCount() == 0 },
                    action = {
                        it.chatAppDao().create(ChatApp.getPredefinedChatApps(dateUtils))
                    }
                )
        }
    }
}
