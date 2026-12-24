package com.ashstride.app.domain

/** Wording used on more than one screen, kept in one place so a thing always goes by the same name. */
object Words {
    /**
     * A run, a badge or a star earned with no Mender in it. The stored ids (`PURE`, `indicator_pure`) keep their old name:
     * they are never shown.
     */
    const val FLAWLESS = "Flawless"

    /** Between two short facts on one line. */
    const val DOT = " \u00B7 "

    /** "1 day", "3 days". */
    fun count(n: Int, one: String, many: String = one + "s"): String = "$n " + if (n == 1) one else many
}
