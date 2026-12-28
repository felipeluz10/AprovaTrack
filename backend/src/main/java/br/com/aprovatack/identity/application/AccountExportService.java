package br.com.aprovatack.identity.application;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Versioned export of account-owned study data and its private library/contest catalog. */
@Service
public class AccountExportService {
    private record ScopedTable(String name, String ownerColumn) {}
    private static final List<ScopedTable> TABLES = List.of(
        new ScopedTable("category", "owner_id"),
        new ScopedTable("discipline", "owner_id"),
        new ScopedTable("category_discipline", "user_id"),
        new ScopedTable("learning_content", "owner_id"),
        new ScopedTable("discipline_content", "user_id"),
        new ScopedTable("content_hierarchy", "user_id"),
        new ScopedTable("content_depth", "owner_id"),
        new ScopedTable("content_depth_objective", "owner_id"),
        new ScopedTable("content_depth_prerequisite", "owner_id"),
        new ScopedTable("study_material", "owner_id"),
        new ScopedTable("content_material", "owner_id"),
        new ScopedTable("depth_material", "owner_id"),
        new ScopedTable("material_progress", "owner_id"),
        new ScopedTable("content_material_progress", "owner_id"),
        new ScopedTable("material_reading_position", "owner_id"),
        new ScopedTable("material_reading_session", "owner_id"),
        new ScopedTable("material_reading_segment", "owner_id"),
        new ScopedTable("material_annotation", "owner_id"),
        new ScopedTable("material_reading_position", "owner_id"),
        new ScopedTable("material_reading_session", "owner_id"),
        new ScopedTable("material_reading_segment", "owner_id"),
        new ScopedTable("material_annotation", "owner_id"),
        new ScopedTable("contest", "owner_id"),
        new ScopedTable("notice", "owner_id"),
        new ScopedTable("notice_version", "owner_id"),
        new ScopedTable("notice_item", "owner_id"),
        new ScopedTable("notice_item_content_mapping", "owner_id"),
        new ScopedTable("professional_goal", "owner_id"),
        new ScopedTable("study_availability_setting", "owner_id"),
        new ScopedTable("availability_window", "owner_id"),
        new ScopedTable("availability_rest_day", "owner_id"),
        new ScopedTable("availability_exception", "owner_id"),
        new ScopedTable("study_goal", "owner_id"),
        new ScopedTable("study_goal_progress", "owner_id"),
        new ScopedTable("study_plan", "owner_id"),
        new ScopedTable("study_plan_item", "owner_id"),
        new ScopedTable("study_activity", "owner_id"),
        new ScopedTable("study_session", "owner_id"),
        new ScopedTable("study_session_segment", "owner_id"),
        new ScopedTable("activity_question_result", "owner_id"),
        new ScopedTable("activity_self_assessment", "owner_id"),
        new ScopedTable("study_review", "owner_id"),
        new ScopedTable("study_review_attempt", "owner_id"),
        new ScopedTable("flashcard_deck", "owner_id"),
        new ScopedTable("flashcard", "owner_id"),
        new ScopedTable("flashcard_deck_card", "owner_id"),
        new ScopedTable("flashcard_content", "owner_id"),
        new ScopedTable("flashcard_attempt", "owner_id")
    );
    private final JdbcTemplate jdbc;
    public AccountExportService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(readOnly = true)
    public Map<String, Object> export(UUID ownerId) {
        Map<String, Object> data = new LinkedHashMap<>();
        for (ScopedTable table : TABLES) {
            // Identifiers are fixed by the allowlist; ownerId is always bound.
            data.put(table.name(), jdbc.queryForList(
                "SELECT * FROM app." + table.name() + " WHERE " + table.ownerColumn() + " = ? ORDER BY 1",
                ownerId));
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("schemaVersion", 1);
        result.put("exportedAt", Instant.now());
        result.put("data", data);
        result.put("limitations", List.of(
            "Export includes the account's private library, contest, notice, study and flashcard records.",
            "Referenced external files are not embedded; their metadata and external URLs are preserved.",
            "Authentication credentials, password hashes, tokens and active login sessions are excluded."));
        return result;
    }
}