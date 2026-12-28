package br.com.aprovatack.identity.application;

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
    void exportsAllowlistedLibraryContestAndStudyTablesUsingTheirOwnershipColumns() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        UUID owner = UUID.randomUUID();
        when(jdbc.queryForList(any(String.class), eq(owner))).thenReturn(List.of(Map.of("id", UUID.randomUUID())));
        Map<String, Object> export = new AccountExportService(jdbc).export(owner);
        assertThat(export).containsEntry("schemaVersion", 1);
        @SuppressWarnings("unchecked")
        Map<String, Object> data = (Map<String, Object>) export.get("data");
        assertThat(data).containsKeys("category","discipline","category_discipline","learning_content",
            "discipline_content","content_hierarchy","content_depth","content_depth_objective",
            "content_depth_prerequisite","study_material","content_material","depth_material",
            "material_progress","content_material_progress","material_reading_position",
            "material_reading_session","material_reading_segment","material_annotation",
            "contest","notice","notice_version","notice_item","notice_item_content_mapping",
            "professional_goal","study_availability_setting","availability_window","availability_rest_day",
            "availability_exception","study_goal","study_goal_progress","study_plan","study_plan_item",
            "study_activity","study_session","study_session_segment","activity_question_result",
            "activity_self_assessment","study_review","study_review_attempt","flashcard_deck","flashcard",
            "flashcard_deck_card","flashcard_content","flashcard_attempt");
        assertThat(data).doesNotContainKeys("user_account","auth_session","password_hash","csrf_token");
        verify(jdbc, atLeastOnce()).queryForList(contains("WHERE owner_id = ? ORDER BY 1"), eq(owner));
        verify(jdbc, atLeastOnce()).queryForList(contains("WHERE user_id = ? ORDER BY 1"), eq(owner));
        verify(jdbc, times(data.size())).queryForList(any(String.class), eq(owner));
    }
}