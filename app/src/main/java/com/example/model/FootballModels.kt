package com.example.model

data class FootballMatch(
    val id: Int = 0,
    val utcDate: String = "",
    val status: String = "",
    val matchday: Int? = null,
    val stage: String? = null,
    val homeTeam: TeamInfo = TeamInfo(),
    val awayTeam: TeamInfo = TeamInfo(),
    val score: MatchScore = MatchScore(),
    val competition: CompetitionInfo = CompetitionInfo()
)

data class TeamInfo(
    val id: Int = 0,
    val name: String = "",
    val shortName: String? = null,
    val tla: String? = null,
    val crest: String? = null
)

data class MatchScore(
    val winner: String? = null,
    val duration: String? = null,
    val fullTime: TeamScore = TeamScore(),
    val halfTime: TeamScore? = null
)

data class TeamScore(
    val home: Int? = null,
    val away: Int? = null
)

data class CompetitionInfo(
    val id: Int = 0,
    val name: String = "",
    val code: String? = null,
    val type: String? = null,
    val emblem: String? = null
)
