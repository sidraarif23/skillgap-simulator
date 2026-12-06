package com.skillgap.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.dto.AssessmentDtos;
import com.skillgap.model.Question;
import com.skillgap.model.enums.QuestionType;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Converts Question entities into public-safe QuestionView DTOs without leaking answer keys or rubrics.
 */
@Component
public class QuestionMapper {

    private final ObjectMapper objectMapper;

    public QuestionMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public AssessmentDtos.QuestionView toView(Question question) {
        List<AssessmentDtos.OptionItem> options = List.of();
        if (question.getQuestionType() == QuestionType.CONCEPT_CHECK) {
            options = extractOptions(question.getEvaluationConfigJson());
        }
        return new AssessmentDtos.QuestionView(
                question.getId(),
                question.getSkill().getId(),
                question.getSkill().getName(),
                question.getTitle(),
                question.getPrompt(),
                question.getInstructions(),
                question.getHints(),
                question.getQuestionType(),
                question.getDifficulty(),
                question.getDifficulty() != null ? question.getDifficulty().getDisplayLabel() : "Intermediate",
                question.getStarterCode(),
                question.getMaxScore(),
                options,
                question.isPracticeOnly()
        );
    }

    private List<AssessmentDtos.OptionItem> extractOptions(String configJson) {
        List<AssessmentDtos.OptionItem> result = new ArrayList<>();
        try {
            JsonNode root = objectMapper.readTree(configJson);
            for (JsonNode opt : root.path("options")) {
                result.add(new AssessmentDtos.OptionItem(
                        opt.path("key").asText(),
                        opt.path("text").asText()
                ));
            }
        } catch (Exception ignored) {
            // Return empty options if malformed
        }
        return result;
    }
}
