package br.com.aprovatrack.identity.application;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Versioned, owner-scoped export of the user's study data.
 *
 * The table list is an explicit allowlist: credentials, authentication sessions,
 * CSRF state, tokens and application secrets are never exported.
 */
@Service
public class AccountExportService {
    private static final List<String> OWNER_TABLES = List.of(
        "professional_goal",
        "study_availability_setting",
        "availability_window",
        "availability_rest_day",
        "availability_exception",
        "study_goal",
        "study_goal_progress",
        "study_plan",
        "study_plan_item",
        "study_activity",
        "study_session",
        "study_session_segment",
        "activity_question_result",
        "activity_self_assessment",
        "study_review",
        "study_review_attempt",
        "flashcard_deck",
        "flashcard",
        "flashcard_deck_card",
        "flashcard_content",
        "flashcard_attempt"
    );

    private final JdbcTemplate jdbc;

    public AccountExportService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> export(UUID ownerId) {
        Map<String, Object> data = new LinkedHashMap<>();
        for (String table : OWNER_TABLES) {
            // Identifiers come only from the constant allowlist above; ownerId
            // is always supplied as a bind parameter, never interpolated.
            data.put(table, jdbc.queryForList(
                "SELECT * FROM app." + table + " WHERE owner_id = ? ORDER BY 1",
                ownerId
            ));
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("schemaVersion", 1);
        result.put("exportedAt", Instant.now());
        result.put("data", data);
        result.put("limitations", List.of(
            "Export includes the account's study-domain records listed in data.",
            "Referenced library/contest records and external files are not embedded; foreign-key identifiers are preserved.",
            "Authentication credentials, password hashes, tokens and active login sessions are excluded."
        ));
        return result;
    }
}
