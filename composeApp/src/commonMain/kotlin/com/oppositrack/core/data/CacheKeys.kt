package com.oppositrack.core.data

/**
 * Centralized cache key definitions and TTL constants.
 *
 * All persistent cache keys are defined here to avoid typos and make
 * cache invalidation easy to audit. Keys use underscore-separated prefixes
 * so that a pattern-based invalidate (e.g. on logout) is straightforward.
 */
object CacheKeys {

    // =========================================================================
    // KEYS
    // =========================================================================

    /** Full oppositions list with their physical tests (static reference data). */
    const val ALL_OPPOSITIONS = "opp_all"

    /** Per-user profile. Append the userId as suffix. */
    fun userProfile(userId: String) = "user_profile_$userId"

    /** Client list owned by a trainer. Append trainerId as suffix. */
    fun clientsByTrainer(trainerId: String) = "clients_trainer_$trainerId"

    /** Groups managed by a trainer. */
    fun groupsByTrainer(trainerId: String) = "groups_trainer_$trainerId"

    /** Groups a client belongs to. */
    fun groupsByClient(clientId: String) = "groups_client_$clientId"

    /** Training templates created by a trainer. */
    fun templatesByTrainer(trainerId: String) = "templates_trainer_$trainerId"

    // =========================================================================
    // TTLs (in milliseconds)
    // =========================================================================

    /** 24 hours — for static reference data (oppositions, physical tests). */
    const val TTL_24H = 24L * 60 * 60 * 1000

    /** 10 minutes — for user profiles (changes only on user action). */
    const val TTL_10MIN = 10L * 60 * 1000

    /** 5 minutes — for lists that change occasionally (groups, templates, clients). */
    const val TTL_5MIN = 5L * 60 * 1000

    /** 2 minutes — for moderately volatile data. */
    const val TTL_2MIN = 2L * 60 * 1000
}
