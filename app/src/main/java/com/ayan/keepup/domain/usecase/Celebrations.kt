package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.Achievement
import com.ayan.keepup.domain.model.MilestoneCard
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.repository.AchievementRepository
import javax.inject.Inject

/**
 * Celebrating what a session just reached (Phase 4 T6), once: a badge is celebrated if it isn't
 * stored yet; a record if no session at or after this one has set it since (records can be beaten
 * again, so the table keeps the latest).
 */
class Celebrations @Inject constructor(private val achievements: AchievementRepository) {

    /** Of [cards] (what [session] reached, from [SessionMilestones]), those not celebrated yet. */
    suspend fun unseen(session: ProductivitySession, cards: List<MilestoneCard>): List<MilestoneCard> {
        if (cards.isEmpty()) return emptyList()
        val stored = achievements.getAll().associateBy { it.key }
        return cards.filter { card ->
            val row = stored[card.key]
            when (card.kind) {
                MilestoneCard.Kind.MILESTONE -> row == null
                MilestoneCard.Kind.RECORD -> row == null || row.earnedAtMillis < session.startTimeMillis
            }
        }
    }

    /** Remembers [cards] as celebrated, earned by [session]. */
    suspend fun markSeen(session: ProductivitySession, cards: List<MilestoneCard>) {
        cards.forEach { card ->
            val achievement = Achievement(card.key, session.startTimeMillis, session.id, card.value)
            when (card.kind) {
                MilestoneCard.Kind.MILESTONE -> achievements.addBadge(achievement)
                MilestoneCard.Kind.RECORD -> achievements.putRecord(achievement)
            }
        }
    }
}
