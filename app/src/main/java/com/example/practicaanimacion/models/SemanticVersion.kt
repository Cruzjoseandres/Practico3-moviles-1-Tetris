package com.example.practicaanimacion.models

data class SemanticVersion(val major: Int, val minor: Int, val patch: Int, val preRelease: String? = null) : Comparable<SemanticVersion> {
    override fun compareTo(other: SemanticVersion): Int {
        compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch }).let { if (it != 0) return it }
        val a = preRelease ?: return if (other.preRelease == null) 0 else 1
        val b = other.preRelease ?: return -1
        val left = a.split('.'); val right = b.split('.')
        for (i in 0 until minOf(left.size, right.size)) {
            val x = left[i]; val y = right[i]
            val n = x.toIntOrNull(); val m = y.toIntOrNull()
            val comparison = when {
                n != null && m != null -> n.compareTo(m)
                n != null -> -1
                m != null -> 1
                else -> x.compareTo(y)
            }
            if (comparison != 0) return comparison
        }
        return left.size.compareTo(right.size)
    }
    companion object {
        fun parse(value: String): SemanticVersion? {
            val match = Regex("^v?(\\d+)\\.(\\d+)(?:\\.(\\d+))?(?:-([0-9A-Za-z.-]+))?(?:\\+[0-9A-Za-z.-]+)?$").matchEntire(value.trim()) ?: return null
            return SemanticVersion(
                match.groupValues[1].toIntOrNull() ?: return null,
                match.groupValues[2].toIntOrNull() ?: return null,
                match.groupValues[3].ifEmpty { "0" }.toIntOrNull() ?: return null,
                match.groupValues[4].ifEmpty { null }
            )
        }
    }
}
