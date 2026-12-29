package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProxyServerDao {
    @Query("SELECT * FROM proxy_servers ORDER BY groupName ASC, sortOrder ASC, id DESC")
    fun observeAll(): Flow<List<ProxyServerEntity>>

    @Query("SELECT * FROM proxy_servers ORDER BY groupName ASC, sortOrder ASC, id DESC")
    suspend fun getAllOnce(): List<ProxyServerEntity>

    @Query("SELECT * FROM proxy_servers WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ProxyServerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(server: ProxyServerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(servers: List<ProxyServerEntity>)

    @Update
    suspend fun update(server: ProxyServerEntity)

    @Query("UPDATE proxy_servers SET latencyMs = :latencyMs, isReachable = :reachable, lastTestedAt = :testedAt WHERE id = :id")
    suspend fun updateLatency(id: Long, latencyMs: Int?, reachable: Boolean, testedAt: Long)

    @Query("DELETE FROM proxy_servers WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM proxy_servers WHERE subscriptionId = :subscriptionId")
    suspend fun deleteBySubscription(subscriptionId: Long)
}

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscriptions ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SubscriptionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(subscription: SubscriptionEntity): Long

    @Update
    suspend fun update(subscription: SubscriptionEntity)

    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ConfigProfileDao {
    @Query("SELECT * FROM config_profiles ORDER BY isActive DESC, updatedAt DESC")
    fun observeAll(): Flow<List<ConfigProfileEntity>>

    @Query("SELECT * FROM config_profiles WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<ConfigProfileEntity?>

    @Query("SELECT * FROM config_profiles WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveOnce(): ConfigProfileEntity?

    @Query("SELECT COUNT(*) FROM config_profiles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: ConfigProfileEntity): Long

    @Update
    suspend fun update(profile: ConfigProfileEntity)

    @Query("UPDATE config_profiles SET isActive = CASE WHEN id = :activeId THEN 1 ELSE 0 END")
    suspend fun setActive(activeId: Long)

    @Query("DELETE FROM config_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface RoutingRuleDao {
    @Query("SELECT * FROM routing_rules WHERE configId = :configId ORDER BY priority ASC, id ASC")
    fun observeByConfig(configId: Long): Flow<List<RoutingRuleEntity>>

    @Query("SELECT * FROM routing_rules WHERE configId = :configId ORDER BY priority ASC, id ASC")
    suspend fun getByConfigOnce(configId: Long): List<RoutingRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: RoutingRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rules: List<RoutingRuleEntity>)

    @Update
    suspend fun update(rule: RoutingRuleEntity)

    @Query("DELETE FROM routing_rules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM routing_rules WHERE configId = :configId")
    suspend fun deleteByConfig(configId: Long)
}

@Dao
interface RewriteRuleDao {
    @Query("SELECT * FROM rewrite_rules ORDER BY id ASC")
    fun observeAll(): Flow<List<RewriteRuleEntity>>

    @Query("SELECT * FROM rewrite_rules WHERE enabled = 1 ORDER BY id ASC")
    suspend fun getEnabledOnce(): List<RewriteRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: RewriteRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rules: List<RewriteRuleEntity>)

    @Update
    suspend fun update(rule: RewriteRuleEntity)

    @Delete
    suspend fun delete(rule: RewriteRuleEntity)
}

@Dao
interface DnsHostDao {
    @Query("SELECT * FROM dns_hosts ORDER BY domain ASC")
    fun observeAll(): Flow<List<DnsHostEntity>>

    @Query("SELECT * FROM dns_hosts WHERE enabled = 1")
    suspend fun getEnabledOnce(): List<DnsHostEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(host: DnsHostEntity): Long

    @Update
    suspend fun update(host: DnsHostEntity)

    @Delete
    suspend fun delete(host: DnsHostEntity)
}

@Dao
interface TrafficLogDao {
    @Query("SELECT * FROM traffic_logs ORDER BY timestamp DESC LIMIT 250")
    fun observeRecent(): Flow<List<TrafficLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: TrafficLogEntity): Long

    @Query("DELETE FROM traffic_logs")
    suspend fun clearAll()

    @Query("DELETE FROM traffic_logs WHERE id NOT IN (SELECT id FROM traffic_logs ORDER BY timestamp DESC LIMIT 400)")
    suspend fun pruneOld()
}
