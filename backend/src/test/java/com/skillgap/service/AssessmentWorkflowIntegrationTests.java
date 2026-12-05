package com.skillgap.service;

import com.skillgap.dto.AssessmentDtos;
import com.skillgap.dto.AuthDtos;
import com.skillgap.dto.ReportDtos;
import com.skillgap.dto.RoleDtos;
import com.skillgap.model.enums.ProficiencyStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("dev")
class AssessmentWorkflowIntegrationTests {

    @Autowired
    private AuthService authService;

    @Autowired
    private RoleService roleService;

    @Autowired
    private AssessmentService assessmentService;

    @Autowired
    private ReportAndProgressService reportAndProgressService;

    @Test
    void fullAssessmentReportSeparatesDemonstratedNeedsImprovementAndUntested() {
        AuthDtos.AuthResponse login = authService.login(
                new AuthDtos.LoginRequest("student@skillgap.edu", "student123"));
        Long userId = login.user().id();

        List<RoleDtos.JobRoleDto> roles = roleService.listRoles();
        assertFalse(roles.isEmpty());
        Long roleId = roles.get(0).id();

        AssessmentDtos.AttemptDetailResponse attempt = assessmentService.startAttempt(userId, roleId);
        assertEquals(12, attempt.questions().size());

        // Answer all SQL questions correctly -> SQL should be DEMONSTRATED
        for (AssessmentDtos.QuestionView q : attempt.questions()) {
            switch (q.title()) {
                case "High-Earning Employees Query" -> assessmentService.submitAnswer(userId, attempt.attemptId(),
                        new AssessmentDtos.SubmitAnswerRequest(q.id(),
                                "SELECT name, salary FROM employees WHERE salary > 60000 ORDER BY salary DESC"));
                case "Department Average Salary Aggregation" -> assessmentService.submitAnswer(userId, attempt.attemptId(),
                        new AssessmentDtos.SubmitAnswerRequest(q.id(),
                                "SELECT d.name AS department_name, AVG(e.salary) AS avg_salary FROM departments d JOIN employees e ON d.id = e.department_id GROUP BY d.id, d.name ORDER BY d.name ASC"));
                case "WHERE vs HAVING in SQL" -> assessmentService.submitAnswer(userId, attempt.attemptId(),
                        new AssessmentDtos.SubmitAnswerRequest(q.id(), "A"));
                // Answer one OOP question wrong -> OOP should be NEEDS_IMPROVEMENT
                case "Runtime Polymorphism Dispatch" -> assessmentService.submitAnswer(userId, attempt.attemptId(),
                        new AssessmentDtos.SubmitAnswerRequest(q.id(), "A"));
                default -> {
                    // Leave JAVA_FUNDAMENTALS and DATA_STRUCTURES unanswered -> UNTESTED
                }
            }
        }

        ReportDtos.AttemptReportResponse report = assessmentService.completeAttempt(userId, attempt.attemptId());
        assertNotNull(report);
        assertEquals(4, report.skillProfile().size());

        ReportDtos.SkillEvidenceDto sqlSkill = report.skillProfile().stream()
                .filter(s -> s.skillCode().equals("SQL")).findFirst().orElseThrow();
        assertEquals(ProficiencyStatus.DEMONSTRATED, sqlSkill.proficiencyStatus());
        assertEquals(0, BigDecimal.valueOf(100).compareTo(sqlSkill.percentage()));

        ReportDtos.SkillEvidenceDto oopSkill = report.skillProfile().stream()
                .filter(s -> s.skillCode().equals("OOP")).findFirst().orElseThrow();
        assertEquals(ProficiencyStatus.NEEDS_IMPROVEMENT, oopSkill.proficiencyStatus());

        ReportDtos.SkillEvidenceDto dsSkill = report.skillProfile().stream()
                .filter(s -> s.skillCode().equals("DATA_STRUCTURES")).findFirst().orElseThrow();
        assertEquals(ProficiencyStatus.UNTESTED, dsSkill.proficiencyStatus());

        assertFalse(report.recommendations().isEmpty());

        List<ReportDtos.AttemptHistoryItem> history = reportAndProgressService.getProgressHistory(userId, roleId);
        assertFalse(history.isEmpty());
    }
}
