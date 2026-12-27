package io.github.gc3.myourai.security

interface KeyVault {
    /** Empty when nothing was saved. Throws when saved keys cannot be read. */
    fun load(): KeyBook

    /** All or nothing. */
    fun save(book: KeyBook)
}
