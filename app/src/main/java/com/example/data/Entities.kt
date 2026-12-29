package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "proxy_servers")
data class ProxyServerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val protocol: String,
    val host: String,
    val port: Int,
    val username: String = "",
    val password: String = "",
    val cipher: String = "",
    val transport: String = "tcp",
    val tls: Boolean = false,
    val sni: String = "",
    val allowInsecure: Boolean = false,
    val path: String = "",
    val plugin: String = "",
    val pluginOpts: String = "",
    val udpRelay: Boolean = true,
    val mux: Boolean = false,
    val subscriptionId: Long? = null,
    val groupName: String = "Local",
    val rawUri: String = "",
    val latencyMs: Int? = null,
    val lastTestedAt: Long = 0L,
    val isReachable: Boolean? = null,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val url: String,
    val nodeCount: Int = 0,
    val lastUpdatedAt: Long = 0L,
    val usedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val expireAt: Long = 0L,
    val autoUpdate: Boolean = true,
    val lastError: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "config_profiles")
data class ConfigProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val sourceUrl: String = "",
    val isActive: Boolean = false,
    val rawContent: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "routing_rules")
data class RoutingRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val configId: Long,
    val type: String,
    val value: String,
    val policy: String,
    val comment: String = "",
    val enabled: Boolean = true,
    val priority: Int = 0,
)

@Entity(tableName = "rewrite_rules")
data class RewriteRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val pattern: String,
    val rewriteType: String,
    val target: String = "",
    val enabled: Boolean = true,
)

@Entity(tableName = "dns_hosts")
data class DnsHostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val domain: String,
    val ipAddress: String,
    val enabled: Boolean = true,
)

@Entity(tableName = "traffic_logs")
data class TrafficLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val host: String,
    val port: Int = 443,
    val method: String = "CONNECT",
    val protocol: String = "HTTPS",
    val matchedRule: String = "",
    val policy: String = "DIRECT",
    val serverName: String = "",
    val latencyMs: Long = 0L,
    val uploadBytes: Long = 0L,
    val downloadBytes: Long = 0L,
    val status: String = "OK",
    val detail: String = "",
)
