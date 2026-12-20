package com.chanakya4code.inkforge.vision

import com.chanakya4code.inkforge.core.Config
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin two-pass union-find 8-connected components labeller (Part G6).
 */
object ConnectedComponents {
    fun label(
        inkMask: ByteArray,
        colorClass: ByteArray,
        width: Int,
        height: Int,
        minAreaPx: Int = Config.MIN_BLOB_AREA_PX,
    ): ComponentsResult {
        val total = width * height
        val rawLabels = IntArray(total)
        // Conservative capacity for disjoint provisional labels.
        var parent = IntArray(min(max(total / 8, 1024), total + 1))
        var nextLabel = 1

        fun ensureCapacity(label: Int) {
            if (label >= parent.size) {
                parent = parent.copyOf(max(parent.size * 2, label + 1024))
            }
        }

        fun find(a: Int): Int {
            var x = a
            while (parent[x] != x) {
                parent[x] = parent[parent[x]]
                x = parent[x]
            }
            return x
        }

        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra == rb) return
            if (ra < rb) parent[rb] = ra else parent[ra] = rb
        }

        // Pass 1: 8-connectivity against already-visited neighbors (NW, N, NE, W).
        for (y in 0 until height) {
            val rowOff = y * width
            val hasNorth = y > 0
            for (x in 0 until width) {
                val idx = rowOff + x
                if (inkMask[idx].toInt() == 0) continue

                var smallest = 0
                if (x > 0) {
                    val wLab = rawLabels[idx - 1]
                    if (wLab != 0) smallest = wLab
                }
                if (hasNorth) {
                    val nIdx = idx - width
                    if (x > 0) {
                        val nw = rawLabels[nIdx - 1]
                        if (nw != 0) {
                            if (smallest == 0) smallest = nw else union(smallest, nw)
                            smallest = find(smallest)
                        }
                    }
                    val n = rawLabels[nIdx]
                    if (n != 0) {
                        if (smallest == 0) smallest = n else union(smallest, n)
                        smallest = find(smallest)
                    }
                    if (x + 1 < width) {
                        val ne = rawLabels[nIdx + 1]
                        if (ne != 0) {
                            if (smallest == 0) smallest = ne else union(smallest, ne)
                            smallest = find(smallest)
                        }
                    }
                }

                if (smallest == 0) {
                    ensureCapacity(nextLabel)
                    parent[nextLabel] = nextLabel
                    rawLabels[idx] = nextLabel
                    nextLabel++
                } else {
                    rawLabels[idx] = smallest
                }
            }
        }

        if (nextLabel == 1) {
            return ComponentsResult(IntArray(total), emptyList())
        }

        // Accumulate stats by root label.
        val area = IntArray(nextLabel)
        val minX = IntArray(nextLabel) { width }
        val minY = IntArray(nextLabel) { height }
        val maxX = IntArray(nextLabel) { -1 }
        val maxY = IntArray(nextLabel) { -1 }
        val sumX = LongArray(nextLabel)
        val sumY = LongArray(nextLabel)
        val votes = Array(nextLabel) { IntArray(ColorClass.entries.size) }

        for (y in 0 until height) {
            val rowOff = y * width
            for (x in 0 until width) {
                val idx = rowOff + x
                val raw = rawLabels[idx]
                if (raw == 0) continue
                val root = find(raw)
                rawLabels[idx] = root
                area[root]++
                if (x < minX[root]) minX[root] = x
                if (x > maxX[root]) maxX[root] = x
                if (y < minY[root]) minY[root] = y
                if (y > maxY[root]) maxY[root] = y
                sumX[root] += x.toLong()
                sumY[root] += y.toLong()
                val cc = colorClass[idx].toInt()
                if (cc > 0 && cc < votes[root].size) {
                    votes[root][cc]++
                }
            }
        }

        // Drop blobs below minAreaPx and compact ids 1..M.
        val rootToCompact = IntArray(nextLabel)
        val blobs = mutableListOf<BlobStats>()
        var compactId = 1
        for (root in 1 until nextLabel) {
            if (parent[root] != root) continue
            if (area[root] < minAreaPx) continue
            rootToCompact[root] = compactId
            blobs.add(
                BlobStats(
                    id = compactId,
                    area = area[root],
                    minX = minX[root],
                    minY = minY[root],
                    maxX = maxX[root],
                    maxY = maxY[root],
                    sumX = sumX[root],
                    sumY = sumY[root],
                    colorVotes = votes[root],
                )
            )
            compactId++
        }

        // Pass 2: rewrite pixel labels with compact ids (0 for dropped specks).
        for (i in 0 until total) {
            val r = rawLabels[i]
            if (r != 0) rawLabels[i] = rootToCompact[r]
        }

        return ComponentsResult(rawLabels, blobs)
    }
}
