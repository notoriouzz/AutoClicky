/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.input

enum class Phase { DOWN, MOVE, UP, CANCEL }

/** One finger event. The clock behind [timeMs] depends on the source, only differences are meaningful. */
data class TouchSample(val pointer: Int, val phase: Phase, val x: Int, val y: Int, val timeMs: Long)
