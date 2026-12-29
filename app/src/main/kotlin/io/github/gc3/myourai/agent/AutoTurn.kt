package io.github.gc3.myourai.agent

/**
 * One answer from the first company that can give it. [turn] is called for one company at a time,
 * in order. Each event comes with the company it is about.
 */
fun takeAutoTurn(providers: List<String>, turn: (String) -> Sequence<TurnEvent>): Sequence<Pair<String, TurnEvent>> =
    sequence {
        var failed: Pair<String, TurnEvent.Failed>? = null
        for (provider in providers) {
            for (event in turn(provider)) {
                // A company with no key to use now is passed over without a word.
                if (event == TurnEvent.NoUsableKey) continue
                failed?.let { (from, why) ->
                    yield(from to TurnEvent.Moved(why.key, why.failure, provider))
                    failed = null
                }
                if (event is TurnEvent.Failed) {
                    failed = provider to event
                } else {
                    yield(provider to event)
                    if (event is TurnEvent.Finished) return@sequence
                }
            }
        }
        val last = failed
        if (last != null) yield(last) else yield(providers.first() to TurnEvent.NoUsableKey)
    }
