package com.example.hardware

import kotlin.math.abs

/**
 * Lightweight, real Kotlin Chess Engine for Even G1 Glasses Chess vs AI.
 * Board uses 8x8 chars: uppercase = White (P,N,B,R,Q,K), lowercase = Black (p,n,b,r,q,k), '.' = empty.
 * Row 0 = rank 8 (Black back rank), Row 7 = rank 1 (White back rank).
 */
data class ChessMove(
    val fromRow: Int,
    val fromCol: Int,
    val toRow: Int,
    val toCol: Int
) {
    fun toCoordString(): String = "${('a' + fromCol)}${8 - fromRow}-${('a' + toCol)}${8 - toRow}"
}

data class ChessGameState(
    val board: List<String> = ChessEngine.initialBoard(),
    val whiteToMove: Boolean = true,
    val lastMoveText: String = "Din tur (Hvit)",
    val statusText: String = "Si f.eks. «e2 e4» eller trykk brikker",
    val moveCount: Int = 0,
    val gameOver: Boolean = false
)

object ChessEngine {

    fun initialBoard(): List<String> = listOf(
        "rnbqkbnr",
        "pppppppp",
        "........",
        "........",
        "........",
        "........",
        "PPPPPPPP",
        "RNBQKBNR"
    )

    fun parseUserMove(input: String, state: ChessGameState): ChessMove? {
        val clean = input.lowercase().replace("til", " ").replace("-", " ").trim()
        val coords = Regex("[a-h][1-8]").findAll(clean).map { it.value }.toList()
        if (coords.size >= 2) {
            val fromCol = coords[0][0] - 'a'
            val fromRow = 8 - (coords[0][1] - '0')
            val toCol = coords[1][0] - 'a'
            val toRow = 8 - (coords[1][1] - '0')
            val candidate = ChessMove(fromRow, fromCol, toRow, toCol)
            val legal = generatePseudoLegalMoves(state.board, white = true)
            return legal.firstOrNull { it == candidate }
        }
        if (coords.size == 1) {
            val toCol = coords[0][0] - 'a'
            val toRow = 8 - (coords[0][1] - '0')
            val legal = generatePseudoLegalMoves(state.board, white = true)
            return legal.firstOrNull { it.toRow == toRow && it.toCol == toCol }
        }
        return null
    }

    fun applyMove(state: ChessGameState, move: ChessMove): ChessGameState {
        val grid = state.board.map { it.toCharArray() }.toTypedArray()
        val piece = grid[move.fromRow][move.fromCol]
        val captured = grid[move.toRow][move.toCol]
        grid[move.fromRow][move.fromCol] = '.'
        // Auto-promote pawns to Queen
        val placed = when {
            piece == 'P' && move.toRow == 0 -> 'Q'
            piece == 'p' && move.toRow == 7 -> 'q'
            else -> piece
        }
        grid[move.toRow][move.toCol] = placed
        val newBoard = grid.map { String(it) }
        val kingCaptured = captured == 'k' || captured == 'K'
        val nextWhite = !state.whiteToMove
        val moveStr = move.toCoordString()
        val status = when {
            captured == 'k' -> "Sjakkmatt! Du vant!"
            captured == 'K' -> "AI vant! Trykk Nytt Parti"
            nextWhite -> "Din tur (Hvit)"
            else -> "AI tenker…"
        }
        return ChessGameState(
            board = newBoard,
            whiteToMove = nextWhite,
            lastMoveText = "${if (state.whiteToMove) "Hvit" else "Sort"}: $moveStr",
            statusText = status,
            moveCount = state.moveCount + 1,
            gameOver = kingCaptured
        )
    }

    fun chooseAiMove(state: ChessGameState): ChessMove? {
        val moves = generatePseudoLegalMoves(state.board, white = false)
        if (moves.isEmpty()) return null
        var bestMove = moves.first()
        var bestScore = Int.MIN_VALUE

        for (m in moves) {
            val after = applyMove(state, m)
            var score = evaluateBoard(after.board)
            // 1-ply opponent reply penalty (minimax depth 2)
            val whiteReplies = generatePseudoLegalMoves(after.board, white = true)
            var worstForBlack = Int.MAX_VALUE
            for (r in whiteReplies) {
                val afterReply = applyMove(after, r)
                val eval = evaluateBoard(afterReply.board)
                if (eval < worstForBlack) worstForBlack = eval
            }
            if (whiteReplies.isNotEmpty()) score = worstForBlack
            if (score > bestScore) {
                bestScore = score
                bestMove = m
            }
        }
        return bestMove
    }

    fun generateLegalMovesForSquare(board: List<String>, row: Int, col: Int, white: Boolean): List<ChessMove> {
        return generatePseudoLegalMoves(board, white).filter { it.fromRow == row && it.fromCol == col }
    }

    private fun evaluateBoard(board: List<String>): Int {
        var score = 0 // positive favors Black (AI)
        for (r in 0..7) {
            for (c in 0..7) {
                val ch = board[r][c]
                if (ch == '.') continue
                val base = when (ch.lowercaseChar()) {
                    'p' -> 100
                    'n' -> 320
                    'b' -> 330
                    'r' -> 500
                    'q' -> 900
                    'k' -> 20000
                    else -> 0
                }
                val centerBonus = (3 - abs(3.5 - r).toInt()) * 6 + (3 - abs(3.5 - c).toInt()) * 6
                if (ch.isLowerCase()) score += base + centerBonus else score -= (base + centerBonus)
            }
        }
        return score
    }

    private fun generatePseudoLegalMoves(board: List<String>, white: Boolean): List<ChessMove> {
        val moves = mutableListOf<ChessMove>()
        for (r in 0..7) {
            for (c in 0..7) {
                val ch = board[r][c]
                if (ch == '.') continue
                if (white != ch.isUpperCase()) continue
                when (ch.lowercaseChar()) {
                    'p' -> {
                        val dir = if (white) -1 else 1
                        val startRow = if (white) 6 else 1
                        if (inBounds(r + dir, c) && board[r + dir][c] == '.') {
                            moves.add(ChessMove(r, c, r + dir, c))
                            if (r == startRow && board[r + 2 * dir][c] == '.') {
                                moves.add(ChessMove(r, c, r + 2 * dir, c))
                            }
                        }
                        for (dc in listOf(-1, 1)) {
                            val nr = r + dir
                            val nc = c + dc
                            if (inBounds(nr, nc) && isEnemy(board[nr][nc], white)) {
                                moves.add(ChessMove(r, c, nr, nc))
                            }
                        }
                    }
                    'n' -> {
                        val deltas = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
                        for ((dr, dc) in deltas) {
                            val nr = r + dr
                            val nc = c + dc
                            if (inBounds(nr, nc) && !isFriendly(board[nr][nc], white)) {
                                moves.add(ChessMove(r, c, nr, nc))
                            }
                        }
                    }
                    'b' -> addSliding(board, r, c, white, listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1), moves)
                    'r' -> addSliding(board, r, c, white, listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1), moves)
                    'q' -> addSliding(
                        board, r, c, white,
                        listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1, -1 to 0, 1 to 0, 0 to -1, 0 to 1),
                        moves
                    )
                    'k' -> {
                        for (dr in -1..1) for (dc in -1..1) {
                            if (dr == 0 && dc == 0) continue
                            val nr = r + dr
                            val nc = c + dc
                            if (inBounds(nr, nc) && !isFriendly(board[nr][nc], white)) {
                                moves.add(ChessMove(r, c, nr, nc))
                            }
                        }
                    }
                }
            }
        }
        return moves
    }

    private fun addSliding(
        board: List<String>,
        r: Int,
        c: Int,
        white: Boolean,
        dirs: List<Pair<Int, Int>>,
        out: MutableList<ChessMove>
    ) {
        for ((dr, dc) in dirs) {
            var nr = r + dr
            var nc = c + dc
            while (inBounds(nr, nc)) {
                val target = board[nr][nc]
                if (target == '.') {
                    out.add(ChessMove(r, c, nr, nc))
                } else {
                    if (isEnemy(target, white)) out.add(ChessMove(r, c, nr, nc))
                    break
                }
                nr += dr
                nc += dc
            }
        }
    }

    private fun inBounds(r: Int, c: Int) = r in 0..7 && c in 0..7
    private fun isFriendly(ch: Char, white: Boolean) = ch != '.' && (ch.isUpperCase() == white)
    private fun isEnemy(ch: Char, white: Boolean) = ch != '.' && (ch.isUpperCase() != white)
}
