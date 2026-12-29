package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.rocketDataStore: DataStore<Preferences> by preferencesDataStore(name = "rocketproxy_prefs")

class SettingsStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ROUTING_MODE = stringPreferencesKey("routing_mode")
        val DNS_MODE = stringPreferencesKey("dns_mode")
        val CUSTOM_DOH_URL = stringPreferencesKey("custom_doh_url")
        val LOCAL_HTTP_PORT = intPreferencesKey("local_http_port")
        val LOCAL_SOCKS_PORT = intPreferencesKey("local_socks_port")
        val IPV6_ENABLED = booleanPreferencesKey("ipv6_enabled")
        val UDP_RELAY_ENABLED = booleanPreferencesKey("udp_relay_enabled")
        val BYPASS_LAN = booleanPreferencesKey("bypass_lan")
        val HTTPS_INSPECTION = booleanPreferencesKey("https_inspection")
        val AD_BLOCK_ENABLED = booleanPreferencesKey("ad_block_enabled")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val SCENE_WIFI_MODE = stringPreferencesKey("scene_wifi_mode")
        val SCENE_CELLULAR_MODE = stringPreferencesKey("scene_cellular_mode")
        val TEST_URL = stringPreferencesKey("connectivity_test_url")
        val SELECTED_SERVER_ID = longPreferencesKey("selected_server_id")
    }

    val preferencesFlow: Flow<AppPreferences> = context.rocketDataStore.data.map { prefs ->
        AppPreferences(
            themeMode = ThemeMode.fromString(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name),
            routingMode = RoutingMode.fromString(prefs[Keys.ROUTING_MODE] ?: RoutingMode.CONFIG.name),
            dnsMode = DnsMode.fromString(prefs[Keys.DNS_MODE] ?: DnsMode.DOH_CLOUDFLARE.name),
            customDohUrl = prefs[Keys.CUSTOM_DOH_URL] ?: "",
            localHttpPort = prefs[Keys.LOCAL_HTTP_PORT] ?: 10808,
            localSocksPort = prefs[Keys.LOCAL_SOCKS_PORT] ?: 10809,
            ipv6Enabled = prefs[Keys.IPV6_ENABLED] ?: true,
            udpRelayEnabled = prefs[Keys.UDP_RELAY_ENABLED] ?: true,
            bypassLan = prefs[Keys.BYPASS_LAN] ?: true,
            httpsInspectionEnabled = prefs[Keys.HTTPS_INSPECTION] ?: false,
            adBlockEnabled = prefs[Keys.AD_BLOCK_ENABLED] ?: true,
            autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
            sceneWifiMode = RoutingMode.fromString(prefs[Keys.SCENE_WIFI_MODE] ?: RoutingMode.DIRECT.name),
            sceneCellularMode = RoutingMode.fromString(prefs[Keys.SCENE_CELLULAR_MODE] ?: RoutingMode.CONFIG.name),
            connectivityTestUrl = prefs[Keys.TEST_URL] ?: "https://cp.cloudflare.com/generate_204",
            selectedServerId = prefs[Keys.SELECTED_SERVER_ID],
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.THEME_MODE] = mode.name }
    suspend fun setRoutingMode(mode: RoutingMode) = edit { it[Keys.ROUTING_MODE] = mode.name }
    suspend fun setDnsMode(mode: DnsMode) = edit { it[Keys.DNS_MODE] = mode.name }
    suspend fun setCustomDohUrl(url: String) = edit { it[Keys.CUSTOM_DOH_URL] = url.trim() }
    suspend fun setLocalHttpPort(port: Int) = edit { it[Keys.LOCAL_HTTP_PORT] = port.coerceIn(1024, 65534) }
    suspend fun setLocalSocksPort(port: Int) = edit { it[Keys.LOCAL_SOCKS_PORT] = port.coerceIn(1024, 65534) }
    suspend fun setIpv6Enabled(enabled: Boolean) = edit { it[Keys.IPV6_ENABLED] = enabled }
    suspend fun setUdpRelayEnabled(enabled: Boolean) = edit { it[Keys.UDP_RELAY_ENABLED] = enabled }
    suspend fun setBypassLan(enabled: Boolean) = edit { it[Keys.BYPASS_LAN] = enabled }
    suspend fun setHttpsInspection(enabled: Boolean) = edit { it[Keys.HTTPS_INSPECTION] = enabled }
    suspend fun setAdBlockEnabled(enabled: Boolean) = edit { it[Keys.AD_BLOCK_ENABLED] = enabled }
    suspend fun setAutoReconnect(enabled: Boolean) = edit { it[Keys.AUTO_RECONNECT] = enabled }
    suspend fun setSceneWifiMode(mode: RoutingMode) = edit { it[Keys.SCENE_WIFI_MODE] = mode.name }
    suspend fun setSceneCellularMode(mode: RoutingMode) = edit { it[Keys.SCENE_CELLULAR_MODE] = mode.name }
    suspend fun setTestUrl(url: String) = edit { it[Keys.TEST_URL] = url.trim() }
    suspend fun setSelectedServerId(id: Long?) = edit {
        if (id == null) it.remove(Keys.SELECTED_SERVER_ID) else it[Keys.SELECTED_SERVER_ID] = id
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.rocketDataStore.edit(block)
    }
}
