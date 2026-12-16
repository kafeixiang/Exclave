package io.nekohasekai.sagernet.fmt.matsuri

import io.nekohasekai.sagernet.ktx.*
import io.nekohasekai.sagernet.plugin.MatsuriJSInterface
import io.nekohasekai.sagernet.plugin.MatsuriPluginManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

suspend fun parseShareLink(plgId: String, protocolId: String, link: String): MatsuriBean =
    withContext(Dispatchers.IO) {
        val jsi = MatsuriJSInterface.Default.requireJsi(plgId)
        jsi.lock()
        try {
            jsi.init()

            val jsip = jsi.switchProtocol(protocolId)
            val sharedStorage = jsip.parseShareLink(link)

            MatsuriBean().apply {
                this.plgId = plgId
                this.protocolId = protocolId
                this.sharedStorage = MatsuriBean.tryParseJSON(sharedStorage)
                onSharedStorageSet()
            }
        } catch (e: Exception) {
            Logs.e(e.toString())
            MatsuriBean().apply {
                this.plgId = plgId
                this.protocolId = protocolId
            }
        } finally {
            jsi.unlock()
            // destroy when all link parsed
        }
    }

fun MatsuriBean.toUri(): String? {
    return sharedStorage.getString("shareLink")
}

// Only run in bg process
// seems no concurrent
suspend fun MatsuriBean.updateAllConfig(port: Int) = withContext(Dispatchers.IO) {
    allConfig = null

    val jsi = MatsuriJSInterface.Default.requireJsi(plgId)
    jsi.lock()
    try {
        jsi.init()
        val jsip = jsi.switchProtocol(protocolId)

        // runtime arguments
        val otherArgs = mutableMapOf<String, Any>()
        otherArgs["finalAddress"] = finalAddress
        otherArgs["finalPort"] = finalPort

        val ret = jsip.buildAllConfig(port, this@updateAllConfig, otherArgs)

        // result
        allConfig = parseJson(ret).asJsonObject
    } catch (e: Exception) {
        Logs.e("$e")
    } finally {
        jsi.unlock()
        // destroy when config generated / all tests finished
    }
}

// must call it to update something like serverAddress
fun MatsuriBean.onSharedStorageSet() {
    serverAddress = sharedStorage.getString("serverAddress") ?: "127.0.0.1"
    serverPort = sharedStorage.getInt("serverPort") ?: 1080
    name = sharedStorage.getString("name") ?: ""
}

fun MatsuriBean.haveStandardLink(): Boolean {
    val p = MatsuriPluginManager.findProtocol(protocolId) ?: return false
    return p.protocolConfig.getBoolean("haveStandardLink") ?: false
}

fun MatsuriBean.canShare(): Boolean {
    val p = MatsuriPluginManager.findProtocol(protocolId) ?: return false
    return p.protocolConfig.getBoolean("canShare") ?: false
}
