package com.skillgap.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.model.Question;
import com.skillgap.model.Skill;
import com.skillgap.model.User;
import com.skillgap.model.enums.Difficulty;
import com.skillgap.model.enums.QuestionSourceType;
import com.skillgap.model.enums.QuestionType;
import com.skillgap.model.enums.UserRole;
import com.skillgap.repository.QuestionRepository;
import com.skillgap.repository.SkillRepository;
import com.skillgap.repository.UserRepository;
import com.skillgap.service.RoleService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;

/**
 * Seeds demo accounts (with real BCrypt hashes) and loads the reviewed question bank
 * from classpath:seed/questions.json on application startup.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final SkillRepository skillRepository;
    private final QuestionRepository questionRepository;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;

    public DataInitializer(UserRepository userRepository,
                           SkillRepository skillRepository,
                           QuestionRepository questionRepository,
                           PasswordEncoder passwordEncoder,
                           ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.skillRepository = skillRepository;
        this.questionRepository = questionRepository;
        this.passwordEncoder = passwordEncoder;
        this.objectMapper = objectMapper;
    }

    @Override
    public void run(String... args) throws Exception {
        seedDemoUsers();
        seedQuestionBank();
    }

    private void seedDemoUsers() {
        createUserIfMissing("Aarav Sharma (Demo Student)", "student@skillgap.edu", "student123", UserRole.STUDENT);
        createUserIfMissing("Priya Nair (Training Coordinator)", "trainer@skillgap.edu", "trainer123", UserRole.TRAINER);
    }

    private void createUserIfMissing(String fullName, String email, String rawPassword, UserRole role) {
        if (!userRepository.existsByEmailIgnoreCase(email)) {
            User user = new User();
            user.setFullName(fullName);
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode(rawPassword));
            user.setUserRole(role);
            userRepository.save(user);
        }
    }

    private void seedQuestionBank() throws Exception {
        ClassPathResource resource = new ClassPathResource("seed/questions.json");
        try (InputStream is = resource.getInputStream()) {
            JsonNode array = objectMapper.readTree(is);
            for (JsonNode node : array) {
                String title = node.path("title").asText();
                if (questionRepository.existsByTitle(title)) {
                    continue;
                }
                String skillCode = node.path("skillCode").asText();
                Skill skill = skillRepository.findByCode(skillCode)
                        .orElseThrow(() -> new IllegalStateException("Missing seeded skill: " + skillCode));

                Question q = new Question();
                q.setSkill(skill);
                q.setTitle(title);
                q.setNormalizedTitle(RoleService.normalizeTitle(title));
                q.setPrompt(node.path("prompt").asText());
                q.setQuestionType(QuestionType.valueOf(node.path("questionType").asText()));
                q.setDifficulty(Difficulty.valueOf(node.path("difficulty").asText()));
                q.setSourceType(QuestionSourceType.SEEDED);
                q.setStarterCode(node.path("starterCode").asText(""));
                q.setEvaluationConfigJson(objectMapper.writeValueAsString(node.path("evaluationConfig")));
                q.setMaxScore(BigDecimal.valueOf(node.path("maxScore").asDouble(10.0)));
                q.setPracticeOnly(node.path("practiceOnly").asBoolean(false));
                q.setExplanation(node.path("explanation").asText(""));
                questionRepository.save(q);
            }
        }
    }
}
