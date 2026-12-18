package com.example.lionora.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.lionora.engine.ArmyColor
import com.example.lionora.engine.TimeControlOption
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlin.random.Random

class FirestoreKingdomRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // ---------------- USER PROFILE & ROYAL SHOP ----------------

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Signed-in user changed; refusing cross-user profile write." }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().awaitResult()
            if (!snap.exists()) {
                val safeName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Royal Knight")
                    .take(40)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "rating" to 1200L,
                    "coins" to 500L,
                    "gems" to 25L,
                    "wins" to 0L,
                    "losses" to 0L,
                    "draws" to 0L,
                    "unlockedThemes" to listOf(RoyalShopTheme.CLASSIC_NAVY.id),
                    "equippedTheme" to RoyalShopTheme.CLASSIC_NAVY.id,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).awaitResult()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid) { "Cannot observe another user's private profile." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun equipTheme(uid: String, theme: RoyalShopTheme): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            db.collection("users").document(uid).update(
                mapOf(
                    "equippedTheme" to theme.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun purchaseAndEquipTheme(
        uid: String,
        theme: RoyalShopTheme,
        profile: UserProfile,
        payWithGems: Boolean = false
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            require(theme.id !in profile.unlockedThemes) { "Theme already unlocked" }

            val nextCoins: Long
            val nextGems: Long
            if (payWithGems && theme.gemPrice > 0) {
                require(profile.gems >= theme.gemPrice) { "Not enough Royal Gems" }
                nextCoins = profile.coins
                nextGems = profile.gems - theme.gemPrice
            } else {
                require(theme.coinPrice > 0 && profile.coins >= theme.coinPrice) { "Not enough Kingdom Coins" }
                nextCoins = profile.coins - theme.coinPrice
                nextGems = profile.gems
            }

            val nextUnlocked = (profile.unlockedThemes + theme.id).distinct()
            db.collection("users").document(uid).update(
                mapOf(
                    "coins" to nextCoins,
                    "gems" to nextGems,
                    "unlockedThemes" to nextUnlocked,
                    "equippedTheme" to theme.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMatchOutcomeReward(
        uid: String,
        profile: UserProfile,
        won: Boolean,
        draw: Boolean,
        coinBonus: Int,
        gemBonus: Int,
        ratingDelta: Int
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val safeCoins = coinBonus.coerceIn(0, 200).toLong()
            val safeGems = gemBonus.coerceIn(0, 10).toLong()
            val safeDelta = ratingDelta.coerceIn(-40, 40).toLong()
            val nextRating = (profile.rating + safeDelta).coerceIn(100L, 4000L)

            db.collection("users").document(uid).update(
                mapOf(
                    "coins" to (profile.coins + safeCoins),
                    "gems" to (profile.gems + safeGems),
                    "rating" to nextRating,
                    "wins" to (profile.wins + if (won) 1L else 0L),
                    "losses" to (profile.losses + if (!won && !draw) 1L else 0L),
                    "draws" to (profile.draws + if (draw) 1L else 0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---------------- ONLINE MATCHMAKING ----------------

    suspend fun enterMatchmakingQueue(
        uid: String,
        displayName: String,
        rating: Long,
        timeControl: TimeControlOption
    ): Result<String?> {
        val queuePath = "matchmaking_queue"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val tcName = if (timeControl == TimeControlOption.UNLIMITED) {
                TimeControlOption.RAPID_10_5.name
            } else {
                timeControl.name
            }

            // Look for an opponent already waiting
            val waitingSnap = db.collection(queuePath)
                .whereEqualTo("status", "waiting")
                .get()
                .awaitResult()

            val opponentTicket = waitingSnap.documents
                .mapNotNull { it.toObject(MatchmakingTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .firstOrNull { it.userId != uid && it.timeControl == tcName }

            if (opponentTicket != null) {
                val matchRef = db.collection("matches").document()
                val matchId = matchRef.id
                val tcOpt = TimeControlOption.entries.firstOrNull { it.name == tcName } ?: TimeControlOption.RAPID_10_5
                val initialMs = tcOpt.minutes * 60_000L

                val matchPayload = mapOf(
                    "hostUid" to uid,
                    "goldUid" to opponentTicket.userId,
                    "silverUid" to uid,
                    "goldName" to opponentTicket.displayName.take(40).ifBlank { "Royal Gold" },
                    "silverName" to displayName.take(40).ifBlank { "Royal Silver" },
                    "memberUids" to listOf(opponentTicket.userId, uid),
                    "mode" to "online",
                    "timeControl" to tcOpt.name,
                    "fen" to START_FEN,
                    "movesAlg" to emptyList<String>(),
                    "turn" to ArmyColor.ROYAL_GOLD.name,
                    "status" to "active",
                    "outcome" to "none",
                    "goldRemainingMillis" to initialMs,
                    "silverRemainingMillis" to initialMs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )

                val batch = db.batch()
                batch.set(matchRef, matchPayload)
                batch.update(
                    db.collection(queuePath).document(opponentTicket.userId),
                    mapOf(
                        "status" to "matched",
                        "matchedMatchId" to matchId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val paired = try {
                    batch.commit().awaitResult()
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("FirestoreKingdomRepo", "Opponent ticket claimed concurrently, queueing instead", e)
                    false
                }
                if (paired) {
                    return Result.success(matchId)
                }
            }

            // Clear any stale previous ticket (e.g. an old 'matched' doc) so create rules apply cleanly
            db.collection(queuePath).document(uid).delete().awaitResult()

            // No opponent yet — register own waiting ticket
            val ticketPayload = mapOf(
                "userId" to uid,
                "displayName" to displayName.take(40).ifBlank { "Royal Knight" },
                "rating" to rating.coerceIn(100L, 4000L),
                "timeControl" to tcName,
                "status" to "waiting",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection(queuePath).document(uid).set(ticketPayload).awaitResult()
            Result.success(null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, queuePath)
            Result.failure(e)
        }
    }

    fun observeMyTicket(uid: String): Flow<MatchmakingTicket?> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "matchmaking_queue/$uid"
        emitAll(
            db.collection("matchmaking_queue").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(MatchmakingTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun cancelMatchmaking(uid: String): Result<Unit> {
        val path = "matchmaking_queue/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            db.collection("matchmaking_queue").document(uid).delete().awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---------------- PLAY WITH FRIENDS & LIVE MATCHES ----------------

    suspend fun createFriendRoom(
        uid: String,
        displayName: String,
        timeControl: TimeControlOption
    ): Result<CloudChessMatch> {
        val collectionPath = "matches"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val code = generateRoomCode()
            val matchRef = db.collection(collectionPath).document()
            val initialMs = (if (timeControl == TimeControlOption.UNLIMITED) 0 else timeControl.minutes) * 60_000L
            val safeName = displayName.take(40).ifBlank { "Royal Host" }

            val payload = mapOf(
                "hostUid" to uid,
                "goldUid" to uid,
                "silverUid" to "",
                "goldName" to safeName,
                "silverName" to "",
                "memberUids" to listOf(uid),
                "mode" to "friends",
                "roomCode" to code,
                "timeControl" to timeControl.name,
                "fen" to START_FEN,
                "movesAlg" to emptyList<String>(),
                "turn" to ArmyColor.ROYAL_GOLD.name,
                "status" to "waiting",
                "outcome" to "none",
                "goldRemainingMillis" to initialMs,
                "silverRemainingMillis" to initialMs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            matchRef.set(payload).awaitResult()
            Result.success(
                CloudChessMatch(
                    id = matchRef.id,
                    hostUid = uid,
                    goldUid = uid,
                    silverUid = "",
                    goldName = safeName,
                    silverName = "",
                    memberUids = listOf(uid),
                    mode = "friends",
                    roomCode = code,
                    timeControl = timeControl.name,
                    fen = START_FEN,
                    turn = ArmyColor.ROYAL_GOLD.name,
                    status = "waiting",
                    outcome = "none",
                    goldRemainingMillis = initialMs,
                    silverRemainingMillis = initialMs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, collectionPath)
            Result.failure(e)
        }
    }

    suspend fun joinFriendRoomByCode(
        uid: String,
        displayName: String,
        rawCode: String
    ): Result<CloudChessMatch> {
        val collectionPath = "matches"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val cleanCode = rawCode.trim().uppercase()
            require(cleanCode.length == 6 && cleanCode.all { it in 'A'..'Z' || it in '0'..'9' }) {
                "Room code must be 6 letters/digits"
            }

            val querySnap = db.collection(collectionPath)
                .whereEqualTo("mode", "friends")
                .whereEqualTo("status", "waiting")
                .whereEqualTo("roomCode", cleanCode)
                .get()
                .awaitResult()

            val match = querySnap.documents
                .mapNotNull { it.toObject(CloudChessMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .firstOrNull()
                ?: throw IllegalStateException("No open room found for code $cleanCode")

            if (match.goldUid == uid) {
                return Result.success(match)
            }

            val safeName = displayName.take(40).ifBlank { "Royal Challenger" }
            val nextMembers = listOf(match.goldUid, uid)
            db.collection(collectionPath).document(match.id).update(
                mapOf(
                    "silverUid" to uid,
                    "silverName" to safeName,
                    "memberUids" to nextMembers,
                    "status" to "active",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()

            Result.success(
                match.copy(
                    silverUid = uid,
                    silverName = safeName,
                    memberUids = nextMembers,
                    status = "active"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, collectionPath)
            Result.failure(e)
        }
    }

    fun observeMatch(matchId: String): Flow<CloudChessMatch?> = flow {
        val uid = requireUserId()
        val path = "matches/$matchId"
        emitAll(
            db.collection("matches").document(matchId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(CloudChessMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeMyMatches(uid: String): Flow<List<CloudChessMatch>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "matches"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { qs ->
                    qs.toObjects(CloudChessMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun submitMatchMove(
        matchId: String,
        fen: String,
        lastMoveAlg: String,
        movesAlg: List<String>,
        nextTurn: ArmyColor,
        status: String,
        outcome: String,
        winnerUid: String?,
        goldRemainingMillis: Long,
        silverRemainingMillis: Long
    ): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            requireUserId()
            val payload = buildMap<String, Any> {
                put("fen", fen)
                put("lastMoveAlg", lastMoveAlg)
                put("movesAlg", movesAlg)
                put("turn", nextTurn.name)
                put("status", status)
                put("outcome", outcome)
                if (winnerUid != null) put("winnerUid", winnerUid)
                put("goldRemainingMillis", goldRemainingMillis.coerceAtLeast(0L))
                put("silverRemainingMillis", silverRemainingMillis.coerceAtLeast(0L))
                put("updatedAt", FieldValue.serverTimestamp())
            }

            db.collection("matches").document(matchId).update(payload).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun finishMatchByResignOrTimeout(
        matchId: String,
        outcome: String,
        winnerUid: String?,
        goldRemainingMillis: Long,
        silverRemainingMillis: Long
    ): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            requireUserId()
            val payload = buildMap<String, Any> {
                put("status", "finished")
                put("outcome", outcome)
                if (winnerUid != null) put("winnerUid", winnerUid)
                put("goldRemainingMillis", goldRemainingMillis.coerceAtLeast(0L))
                put("silverRemainingMillis", silverRemainingMillis.coerceAtLeast(0L))
                put("updatedAt", FieldValue.serverTimestamp())
            }

            db.collection("matches").document(matchId).update(payload).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---------------- KINGDOM TOURNAMENTS ----------------

    fun observeActiveTournaments(): Flow<List<KingdomTournament>> = flow {
        val uid = requireUserId()
        val path = "tournaments"
        emitAll(
            db.collection(path)
                .whereIn("status", listOf("open", "in_progress"))
                .snapshots()
                .map { qs ->
                    qs.toObjects(KingdomTournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun createTournament(
        uid: String,
        displayName: String,
        title: String,
        timeControl: TimeControlOption,
        maxPlayers: Int,
        entryFeeCoins: Int
    ): Result<String> {
        val path = "tournaments"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val safeTitle = title.trim().take(50)
            require(safeTitle.length >= 3) { "Tournament title must be at least 3 characters" }
            val validMax = if (maxPlayers == 8) 8L else 4L
            val validEntry = entryFeeCoins.coerceIn(0, 500).toLong()
            val prize = ((validEntry * validMax).coerceAtLeast(200L)).coerceAtMost(5000L)
            val tcName = if (timeControl == TimeControlOption.UNLIMITED) {
                TimeControlOption.BLITZ_5_0.name
            } else {
                timeControl.name
            }
            val safeName = displayName.take(40).ifBlank { "Royal Host" }
            val ref = db.collection(path).document()

            val payload = mapOf(
                "title" to safeTitle,
                "creatorUid" to uid,
                "creatorName" to safeName,
                "timeControl" to tcName,
                "maxPlayers" to validMax,
                "entryFeeCoins" to validEntry,
                "prizeCoins" to prize,
                "participantUids" to listOf(uid),
                "participantNames" to listOf(safeName),
                "participantPoints" to listOf(0L),
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).awaitResult()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinTournament(
        uid: String,
        displayName: String,
        tournament: KingdomTournament
    ): Result<Unit> {
        val path = "tournaments/${tournament.id}"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            require(tournament.status == "open") { "Tournament is already started" }
            require(uid !in tournament.participantUids) { "Already joined tournament" }
            require(tournament.participantUids.size < tournament.maxPlayers) { "Tournament is full" }

            val nextUids = tournament.participantUids + uid
            val nextNames = tournament.participantNames + displayName.take(40).ifBlank { "Knight" }
            val nextPoints = tournament.participantPoints + 0L
            val nextStatus = if (nextUids.size >= tournament.maxPlayers) "in_progress" else "open"

            db.collection("tournaments").document(tournament.id).update(
                mapOf(
                    "participantUids" to nextUids,
                    "participantNames" to nextNames,
                    "participantPoints" to nextPoints,
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startTournamentCup(tournament: KingdomTournament): Result<Unit> {
        val path = "tournaments/${tournament.id}"
        return try {
            val activeUid = requireUserId()
            require(activeUid in tournament.participantUids)
            require(tournament.participantUids.size >= 2) { "Need at least 2 players to start" }
            db.collection("tournaments").document(tournament.id).update(
                mapOf(
                    "status" to "in_progress",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createTournamentMatch(
        uid: String,
        displayName: String,
        tournament: KingdomTournament,
        opponentUid: String,
        opponentName: String
    ): Result<CloudChessMatch> {
        val path = "matches"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val matchRef = db.collection(path).document()
            val tc = TimeControlOption.entries.firstOrNull { it.name == tournament.timeControl }
                ?: TimeControlOption.BLITZ_5_0
            val initialMs = tc.minutes * 60_000L
            val goldName = displayName.take(40).ifBlank { "Royal Gold" }
            val silverName = opponentName.take(40).ifBlank { "Royal Silver" }

            val payload = mapOf(
                "hostUid" to uid,
                "goldUid" to uid,
                "silverUid" to opponentUid,
                "goldName" to goldName,
                "silverName" to silverName,
                "memberUids" to listOf(uid, opponentUid),
                "mode" to "tournament",
                "tournamentId" to tournament.id,
                "timeControl" to tc.name,
                "fen" to START_FEN,
                "movesAlg" to emptyList<String>(),
                "turn" to ArmyColor.ROYAL_GOLD.name,
                "status" to "active",
                "outcome" to "none",
                "goldRemainingMillis" to initialMs,
                "silverRemainingMillis" to initialMs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            matchRef.set(payload).awaitResult()
            Result.success(
                CloudChessMatch(
                    id = matchRef.id,
                    hostUid = uid,
                    goldUid = uid,
                    silverUid = opponentUid,
                    goldName = goldName,
                    silverName = silverName,
                    memberUids = listOf(uid, opponentUid),
                    mode = "tournament",
                    tournamentId = tournament.id,
                    timeControl = tc.name,
                    fen = START_FEN,
                    turn = ArmyColor.ROYAL_GOLD.name,
                    status = "active",
                    outcome = "none",
                    goldRemainingMillis = initialMs,
                    silverRemainingMillis = initialMs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordTournamentMatchResult(
        tournamentId: String,
        goldUid: String,
        silverUid: String,
        winnerUid: String?
    ): Result<Unit> {
        val path = "tournaments/$tournamentId"
        return try {
            requireUserId()
            val snap = db.collection("tournaments").document(tournamentId).get().awaitResult()
            val tourney = snap.toObject(KingdomTournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.success(Unit)
            if (tourney.status == "completed") return Result.success(Unit)

            val updatedPoints = tourney.participantUids.mapIndexed { idx, pUid ->
                val cur = tourney.participantPoints.getOrElse(idx) { 0L }
                when {
                    winnerUid != null && pUid == winnerUid -> cur + 3L
                    winnerUid == null && (pUid == goldUid || pUid == silverUid) -> cur + 1L
                    else -> cur
                }
            }
            val topIdx = updatedPoints.indices.maxByOrNull { updatedPoints[it] } ?: 0
            val champUid = tourney.participantUids.getOrNull(topIdx)
            val champName = tourney.participantNames.getOrNull(topIdx)
            val maxScore = updatedPoints.maxOrNull() ?: 0L
            val completed = maxScore >= 6L || tourney.participantUids.size <= 2

            val payload = buildMap<String, Any> {
                put("participantPoints", updatedPoints)
                put("status", if (completed) "completed" else "in_progress")
                if (completed && champUid != null) put("championUid", champUid)
                if (completed && champName != null) put("championName", champName)
                put("updatedAt", FieldValue.serverTimestamp())
            }

            db.collection("tournaments").document(tournamentId).update(payload).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        } else {
            Log.d("FirestoreKingdomRepo", "Listener terminated during sign-out or cancellation on $path")
        }
    }

    private fun generateRoomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
    }

    private companion object {
        const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
    }
}
