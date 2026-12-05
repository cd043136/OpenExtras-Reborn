package dev.cd.openextras_reborn.common.util

import java.util.function.Function

/** A function of four arguments. Ported from OpenExtras common.util.QuadFunction. */
fun interface QuadFunction<A, B, C, D, R> {
    fun apply(a: A, b: B, c: C, d: D): R

    fun <V> andThen(function: Function<in R, out V>): QuadFunction<A, B, C, D, V> =
        QuadFunction { a, b, c, d -> function.apply(apply(a, b, c, d)) }
}
