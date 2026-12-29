package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProxyServerEntity::class,
        SubscriptionEntity::class,
        ConfigProfileEntity::class,
        RoutingRuleEntity::class,
        RewriteRuleEntity::class,
        DnsHostEntity::class,
        TrafficLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class RocketDatabase : RoomDatabase() {
    abstract fun proxyServerDao(): ProxyServerDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun configProfileDao(): ConfigProfileDao
    abstract fun routingRuleDao(): RoutingRuleDao
    abstract fun rewriteRuleDao(): RewriteRuleDao
    abstract fun dnsHostDao(): DnsHostDao
    abstract fun trafficLogDao(): TrafficLogDao

    companion object {
        @Volatile
        private var INSTANCE: RocketDatabase? = null

        fun getInstance(context: Context): RocketDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RocketDatabase::class.java,
                    "rocketproxy.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
