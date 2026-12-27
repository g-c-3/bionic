package io.github.gc3.myourai.providers

/** Plays a script, with no network and no key (decision 16). */
class FakeProvider(private vararg val script: ChatEvent) : ModelProvider {
    var lastRequest: ChatRequest? = null
        private set

    override fun stream(request: ChatRequest): Sequence<ChatEvent> {
        lastRequest = request
        return script.asSequence()
    }
}
