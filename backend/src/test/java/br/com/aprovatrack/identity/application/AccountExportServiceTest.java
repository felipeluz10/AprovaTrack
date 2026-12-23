package br.com.aprovatrack.identity.application;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AccountExportServiceTest {
    @Test
    void exportsOnlyAllowlistedOwnerScopedStudyTablesAndExcludesCredentials() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        UUID owner = UUID.randomUUID();
        when(jdbc.queryForList(any(String.class), eq(owner))).thenReturn(List.of(Map.of("id", UUID.randomUUID())));
        AccountExportService service = new AccountExportService(jdbc);

        Map<String, Object> export = service.export(owner);

        assertThat(export).containsEntry("schemaVersion", 1);
        @SuppressWarnings("unchecked")
        Map<String, Object> data = (Map<String, Object>) export.get("data");
        assertThat(data).containsKeys("study_goal", "study_activity", "study_session",
            "study_session_segment", "activity_question_result", "activity_self_assessment",
            "study_review", "study_review_attempt", "study_availability_setting",
            "flashcard_deck", "flashcard", "flashcard_deck_card", "flashcard_content", "flashcard_attempt");
        assertThat(data).doesNotContainKeys("user_account", "auth_session", "password_hash", "csrf_token");
        verify(jdbc, atLeastOnce()).queryForList(contains("WHERE owner_id = ? ORDER BY 1"), eq(owner));
        verify(jdbc, times(data.size())).queryForList(any(String.class), eq(owner));
    }
}
