package io.github.gc3.myourai.security

import io.github.gc3.myourai.agent.Formality
import io.github.gc3.myourai.agent.cleanName
import io.github.gc3.myourai.providers.ApiKey
import io.github.gc3.myourai.providers.KeyRing
import io.github.gc3.myourai.providers.KeySlot
import io.github.gc3.myourai.providers.jsonString
import io.github.gc3.myourai.providers.parseJson

/** Everything saved so far: keys, their secrets, consent, the names and how to speak. Not a data class, so it never prints a secret. */
class KeyBook(
    val ring: KeyRing = KeyRing(),
    private val secrets: Map<String, String> = emptyMap(),
    /** Providers the user has agreed to send to. */
    val consented: Set<String> = emptySet(),
    val assistantName: String = "",
    val userName: String = "",
    /** How the assistant's name is said, when the spelling misleads the voice. */
    val pronunciation: String = "",
    val formality: Formality = Formality.BALANCED,
) {
    fun secret(id: String): String = secrets.getValue(id)

    fun add(id: String, providerId: String, secret: String) =
        copy(ring = ring.add(id, providerId), secrets = secrets + (id to secret.trim()))

    fun remove(id: String) = copy(ring = ring.remove(id), secrets = secrets - id)

    fun consent(providerId: String) = copy(consented = consented + providerId)

    fun withNames(assistant: String, user: String, say: String = "") =
        copy(assistantName = cleanName(assistant), userName = cleanName(user), pronunciation = cleanName(say))

    fun withFormality(formality: Formality) = copy(formality = formality)

    private fun copy(
        ring: KeyRing = this.ring,
        secrets: Map<String, String> = this.secrets,
        consented: Set<String> = this.consented,
        assistantName: String = this.assistantName,
        userName: String = this.userName,
        pronunciation: String = this.pronunciation,
        formality: Formality = this.formality,
    ) = KeyBook(ring, secrets, consented, assistantName, userName, pronunciation, formality)

    fun encode(): String {
        val highest = ring.highest.entries.joinToString(",") { "${jsonString(it.key)}:${it.value}" }
        val keys = ring.slots.joinToString(",") { (key) ->
            """{"id":${jsonString(key.id)},"provider":${jsonString(key.providerId)},""" +
                """"number":${key.number},"secret":${jsonString(secret(key.id))}}"""
        }
        val agreed = consented.joinToString(",") { jsonString(it) }
        val names = """"assistant":${jsonString(assistantName)},"user":${jsonString(userName)},"say":${jsonString(pronunciation)},"formality":${jsonString(formality.name)}"""
        return """{$names,"consented":[$agreed],"highest":{$highest},"keys":[$keys]}"""
    }

    companion object {
        /** Throws on anything it cannot read whole, so a damaged record is never half loaded. */
        fun decode(text: String): KeyBook {
            val root = parseJson(text) as Map<*, *>
            val records = (root["keys"] as List<*>).map { it as Map<*, *> }
            val slots = records.map {
                KeySlot(ApiKey(it["id"] as String, it["provider"] as String, (it["number"] as Double).toInt()))
            }
            val highest = (root["highest"] as Map<*, *>).entries.associate {
                it.key as String to (it.value as Double).toInt()
            }
            val secrets = records.associate { it["id"] as String to it["secret"] as String }
            // 0.0.8 and 0.0.9 stored one yes, asked about xAI only.
            val consented = when (val stored = root["consented"]) {
                is Boolean -> if (stored) setOf("grok") else emptySet()
                else -> (stored as List<*>).map { it as String }.toSet()
            }
            return KeyBook(
                KeyRing(slots, highest),
                secrets,
                consented,
                root["assistant"] as? String ?: "",
                root["user"] as? String ?: "",
                root["say"] as? String ?: "",
                Formality.entries.firstOrNull { it.name == root["formality"] } ?: Formality.BALANCED,
            )
        }
    }
}
