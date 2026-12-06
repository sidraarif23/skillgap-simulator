package com.skillgap.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.ai.AiRoleAnalysisClient;
import com.skillgap.ai.JobDescriptionValidator;
import com.skillgap.dto.JobDescriptionDtos;
import com.skillgap.exception.ApiException;
import com.skillgap.model.*;
import com.skillgap.model.enums.*;
import com.skillgap.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes pasted company job descriptions (without web scraping), extracts structured requirements,
 * compares them strictly against verified assessment evidence, and computes transparent job readiness.
 */
@Service
public class JobDescriptionAnalyzerService {

    private static final Logger log = LoggerFactory.getLogger(JobDescriptionAnalyzerService.class);
    private static final int AI_INPUT_CHAR_LIMIT = 8000;
    private static final BigDecimal REQUIRED_WEIGHT = BigDecimal.valueOf(2.00).setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal PREFERRED_WEIGHT = BigDecimal.valueOf(1.00).setScale(2, RoundingMode.HALF_UP);

    private static final Map<String, String> CANONICAL_SKILL_ALIASES = buildAliasMap();
    private static final List<KeywordRule> DETERMINISTIC_SKILL_RULES = buildDeterministicSkillRules();

    private final AiRoleAnalysisClient aiClient;
    private final JobDescriptionValidator validator;
    private final JobDescriptionAnalysisRepository analysisRepository;
    private final JobDescriptionSkillMatchRepository skillMatchRepository;
    private final UserRepository userRepository;
    private final JobRoleRepository jobRoleRepository;
    private final RoleSkillRepository roleSkillRepository;
    private final SkillRepository skillRepository;
    private final AssessmentAttemptRepository attemptRepository;
    private final SkillResultRepository skillResultRepository;
    private final LearningRoadmapRepository roadmapRepository;
    private final RoadmapModuleRepository roadmapModuleRepository;
    private final RoleService roleService;
    private final ObjectMapper objectMapper;
    private final int maxRetries;

    public JobDescriptionAnalyzerService(
            AiRoleAnalysisClient aiClient,
            JobDescriptionValidator validator,
            JobDescriptionAnalysisRepository analysisRepository,
            JobDescriptionSkillMatchRepository skillMatchRepository,
            UserRepository userRepository,
            JobRoleRepository jobRoleRepository,
            RoleSkillRepository roleSkillRepository,
            SkillRepository skillRepository,
            AssessmentAttemptRepository attemptRepository,
            SkillResultRepository skillResultRepository,
            LearningRoadmapRepository roadmapRepository,
            RoadmapModuleRepository roadmapModuleRepository,
            RoleService roleService,
            ObjectMapper objectMapper,
            @Value("${app.ai.max-retries:2}") int maxRetries) {
        this.aiClient = aiClient;
        this.validator = validator;
        this.analysisRepository = analysisRepository;
        this.skillMatchRepository = skillMatchRepository;
        this.userRepository = userRepository;
        this.jobRoleRepository = jobRoleRepository;
        this.roleSkillRepository = roleSkillRepository;
        this.skillRepository = skillRepository;
        this.attemptRepository = attemptRepository;
        this.skillResultRepository = skillResultRepository;
        this.roadmapRepository = roadmapRepository;
        this.roadmapModuleRepository = roadmapModuleRepository;
        this.roleService = roleService;
        this.objectMapper = objectMapper;
        this.maxRetries = maxRetries;
    }

    @Transactional
    public JobDescriptionDtos.JobDescriptionAnalysisResponse analyzeJobDescription(
            Long userId,
            JobDescriptionDtos.AnalyzeJobDescriptionRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));

        String rawText = request != null && request.jobDescription() != null
                ? request.jobDescription().trim()
                : "";
        if (rawText.length() < 20) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Paste a complete job description (at least 20 characters).");
        }
        if (isBareUrlOnly(rawText)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Paste the full job description text rather than a website URL. External job sites are not scraped.");
        }

        JobRole targetRole = resolveTargetRole(userId, request.targetRoleId());

        ExtractionResult extraction = extractStructuredRequirements(rawText);
        EvidenceSnapshot evidence = loadUserAssessmentEvidence(userId, targetRole);

        List<Skill> catalogSkills = skillRepository.findAll();
        List<MatchedRequirementRecord> matches = compareRequirementsAgainstEvidence(
                extraction.extracted(), catalogSkills, evidence);

        ScoreComputation scores = computeTransparentScores(matches, evidence);
        List<JobDescriptionDtos.JdRecommendationDto> recommendations = buildPriorityRecommendations(matches);
        List<JobDescriptionDtos.RoadmapModificationSuggestionDto> roadmapSuggestions =
                buildRoadmapModificationSuggestions(userId, targetRole, matches);

        JobDescriptionAnalysis entity = new JobDescriptionAnalysis();
        entity.setUser(user);
        entity.setTargetRole(targetRole);
        entity.setJobTitle(extraction.extracted().jobTitle());
        entity.setCompanyName(extraction.extracted().companyName());
        entity.setExperienceExpectations(extraction.extracted().experienceExpectations());
        entity.setOriginalDescription(rawText);
        entity.setExtractedRequirementsJson(toJson(extraction.extracted()));
        entity.setJobReadinessScore(scores.jobReadinessScore());
        entity.setGeneralReadinessScore(scores.generalReadinessScore());
        entity.setRequirementCoveragePercent(scores.requirementCoveragePercent());
        entity.setAnalysisSource(extraction.source());

        StoredComparisonPayload comparisonPayload = new StoredComparisonPayload(
                scores.jobReadinessLabel(),
                scores.generalReadinessLabel(),
                scores.generalRoleTitle(),
                scores.calculationFormula(),
                scores.calculationBreakdown(),
                recommendations,
                roadmapSuggestions
        );
        entity.setComparisonResultsJson(toJson(comparisonPayload));

        JobDescriptionAnalysis saved = analysisRepository.save(entity);

        List<JobDescriptionSkillMatch> matchEntities = new ArrayList<>();
        for (MatchedRequirementRecord m : matches) {
            JobDescriptionSkillMatch sm = new JobDescriptionSkillMatch();
            sm.setAnalysis(saved);
            sm.setSkillName(m.skillName());
            sm.setRequirementType(m.requirementType());
            sm.setMatchedSkill(m.matchedSkill());
            sm.setMatchStatus(m.matchStatus());
            sm.setAssessmentScorePercent(m.assessmentScorePercent());
            sm.setRequirementWeight(m.weight());
            sm.setEvidenceNote(m.evidenceNote());
            matchEntities.add(skillMatchRepository.save(sm));
        }

        return buildResponse(saved, extraction.extracted(), comparisonPayload, matchEntities);
    }

    @Transactional(readOnly = true)
    public List<JobDescriptionDtos.JobAnalysisSummaryDto> listAnalyses(Long userId) {
        return analysisRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
                .map(a -> new JobDescriptionDtos.JobAnalysisSummaryDto(
                        a.getId(),
                        a.getJobTitle(),
                        a.getCompanyName(),
                        a.getExperienceExpectations(),
                        a.getJobReadinessScore(),
                        a.getGeneralReadinessScore(),
                        a.getRequirementCoveragePercent(),
                        a.getAnalysisSource(),
                        a.getCreatedAt()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public JobDescriptionDtos.JobDescriptionAnalysisResponse getAnalysis(Long userId, Long analysisId) {
        JobDescriptionAnalysis entity = analysisRepository.findByIdAndUserId(analysisId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Job description analysis not found."));
        JobDescriptionValidator.ExtractedJobDescription extracted =
                fromJson(entity.getExtractedRequirementsJson(), new TypeReference<>() {},
                        new JobDescriptionValidator.ExtractedJobDescription(
                                entity.getJobTitle(), entity.getCompanyName(), entity.getExperienceExpectations(),
                                List.of(), List.of(), List.of(), List.of()));
        StoredComparisonPayload payload =
                fromJson(entity.getComparisonResultsJson(), new TypeReference<>() {},
                        new StoredComparisonPayload(
                                classifyJobReadiness(entity.getJobReadinessScore()),
                                null, null, "", "", List.of(), List.of()));
        List<JobDescriptionSkillMatch> matches = skillMatchRepository.findByAnalysisIdOrderByIdAsc(entity.getId());
        return buildResponse(entity, extracted, payload, matches);
    }

    @Transactional
    public void deleteAnalysis(Long userId, Long analysisId) {
        JobDescriptionAnalysis entity = analysisRepository.findByIdAndUserId(analysisId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Job description analysis not found."));
        analysisRepository.delete(entity);
    }

    private ExtractionResult extractStructuredRequirements(String rawText) {
        if (aiClient.isConfigured()) {
            String boundedText = rawText.length() > AI_INPUT_CHAR_LIMIT
                    ? rawText.substring(0, AI_INPUT_CHAR_LIMIT)
                    : rawText;

            String systemPrompt = """
                    You are an accurate technical job description parser. Return ONLY strictly valid JSON (no markdown commentary) matching:
                    {
                      "jobTitle": "exact role title",
                      "companyName": "company name if mentioned, else null",
                      "experienceExpectations": "years or seniority expected (e.g., 0-1 years / Intern)",
                      "requiredSkills": ["core required technical/foundational skills"],
                      "preferredSkills": ["nice-to-have / preferred skills"],
                      "toolsAndTechnologies": ["specific tools, frameworks, databases, platforms mentioned"],
                      "responsibilities": ["concise bullet summaries of role duties"]
                    }
                    Extract only what is present in the pasted text. Never invent company names or skills not implied by the description.
                    """;

            String userPrompt = "Parse this pasted job description into structured JSON:\n\n" + boundedText;

            int attempts = Math.max(1, maxRetries + 1);
            for (int i = 1; i <= attempts; i++) {
                try {
                    String rawJson = aiClient.requestStructuredJson(systemPrompt, userPrompt);
                    JobDescriptionValidator.ExtractedJobDescription parsed = validator.parseAndValidate(rawJson);
                    return new ExtractionResult(parsed, "AI");
                } catch (Exception ex) {
                    log.warn("AI job description parsing attempt {}/{} failed: {}", i, attempts, ex.getMessage());
                }
            }
        }
        return new ExtractionResult(extractDeterministically(rawText), "DETERMINISTIC");
    }

    /**
     * Deterministic extractor used cleanly when AI is disabled or returns malformed output.
     */
    public JobDescriptionValidator.ExtractedJobDescription extractDeterministically(String rawText) {
        String jobTitle = inferJobTitle(rawText);
        String companyName = inferCompanyName(rawText);
        String experience = inferExperience(rawText);

        String lowerFull = rawText.toLowerCase(Locale.ROOT);
        int preferredIndex = findFirstHeadingIndex(lowerFull,
                "preferred", "nice to have", "bonus", "good to have", "plus:");
        String requiredPart = preferredIndex > 0 ? rawText.substring(0, preferredIndex) : rawText;
        String preferredPart = preferredIndex > 0 ? rawText.substring(preferredIndex) : "";

        List<String> requiredSkills = new ArrayList<>();
        List<String> preferredSkills = new ArrayList<>();
        List<String> tools = new ArrayList<>();

        Set<String> seenReq = new HashSet<>();
        Set<String> seenPref = new HashSet<>();
        Set<String> seenTools = new HashSet<>();

        for (KeywordRule rule : DETERMINISTIC_SKILL_RULES) {
            boolean inRequired = rule.pattern().matcher(requiredPart).find();
            boolean inPreferred = !preferredPart.isEmpty() && rule.pattern().matcher(preferredPart).find();

            if (inRequired) {
                if (seenReq.add(rule.displayName().toLowerCase(Locale.ROOT))) {
                    requiredSkills.add(rule.displayName());
                }
                if (rule.tool() && seenTools.add(rule.displayName().toLowerCase(Locale.ROOT))) {
                    tools.add(rule.displayName());
                }
            } else if (inPreferred) {
                if (seenPref.add(rule.displayName().toLowerCase(Locale.ROOT))) {
                    preferredSkills.add(rule.displayName());
                }
                if (rule.tool() && seenTools.add(rule.displayName().toLowerCase(Locale.ROOT))) {
                    tools.add(rule.displayName());
                }
            }
        }

        if (requiredSkills.isEmpty() && preferredSkills.isEmpty()) {
            requiredSkills.add("Software Engineering Fundamentals");
            requiredSkills.add("Problem Solving & Debugging");
        }

        List<String> responsibilities = extractResponsibilities(rawText);

        return new JobDescriptionValidator.ExtractedJobDescription(
                jobTitle,
                companyName,
                experience,
                requiredSkills,
                preferredSkills,
                tools,
                responsibilities
        );
    }

    private EvidenceSnapshot loadUserAssessmentEvidence(Long userId, JobRole targetRole) {
        List<AssessmentAttempt> completedAttempts = attemptRepository
                .findByUserIdAndStatusOrderByAttemptNumberAsc(userId, AttemptStatus.COMPLETED);
        completedAttempts.sort(Comparator.comparing(AssessmentAttempt::getCompletedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(AssessmentAttempt::getId));

        Map<Long, SkillEvidenceRecord> latestEvidenceBySkill = new HashMap<>();
        if (!completedAttempts.isEmpty()) {
            Map<Long, AssessmentAttempt> attemptById = new HashMap<>();
            List<Long> attemptIds = new ArrayList<>();
            for (AssessmentAttempt attempt : completedAttempts) {
                attemptById.put(attempt.getId(), attempt);
                attemptIds.add(attempt.getId());
            }
            Map<Long, List<SkillResult>> resultsByAttempt = new HashMap<>();
            for (SkillResult sr : skillResultRepository.findByAttemptIdInOrderByIdAsc(attemptIds)) {
                resultsByAttempt.computeIfAbsent(sr.getAttempt().getId(), k -> new ArrayList<>()).add(sr);
            }
            // Iterate attempts in ascending completion order so latest completed evidence wins per skill
            for (AssessmentAttempt attempt : completedAttempts) {
                for (SkillResult sr : resultsByAttempt.getOrDefault(attempt.getId(), List.of())) {
                    latestEvidenceBySkill.put(sr.getSkill().getId(), new SkillEvidenceRecord(
                            sr.getSkill(),
                            sr.getPercentage(),
                            sr.getProficiencyStatus(),
                            attempt.getRole().getTitle(),
                            attempt.getAttemptNumber()
                    ));
                }
            }
        }

        // General readiness score comes cleanly from latest completed attempt for targetRole (or most recent overall)
        AssessmentAttempt generalAttempt = null;
        if (targetRole != null) {
            generalAttempt = attemptRepository
                    .findTopByUserIdAndRoleIdAndStatusOrderByAttemptNumberDesc(userId, targetRole.getId(), AttemptStatus.COMPLETED)
                    .orElse(null);
        }
        if (generalAttempt == null && !completedAttempts.isEmpty()) {
            generalAttempt = completedAttempts.get(completedAttempts.size() - 1);
        }

        Set<Long> targetRoleSkillIds = new HashSet<>();
        if (targetRole != null) {
            for (RoleSkill rs : roleSkillRepository.findByRoleIdOrderByIdAsc(targetRole.getId())) {
                targetRoleSkillIds.add(rs.getSkill().getId());
            }
        } else if (generalAttempt != null) {
            for (RoleSkill rs : roleSkillRepository.findByRoleIdOrderByIdAsc(generalAttempt.getRole().getId())) {
                targetRoleSkillIds.add(rs.getSkill().getId());
            }
        }

        return new EvidenceSnapshot(latestEvidenceBySkill, targetRoleSkillIds, generalAttempt);
    }

    private List<MatchedRequirementRecord> compareRequirementsAgainstEvidence(
            JobDescriptionValidator.ExtractedJobDescription extracted,
            List<Skill> catalogSkills,
            EvidenceSnapshot evidence) {
        List<MatchedRequirementRecord> records = new ArrayList<>();
        Set<String> seenNames = new HashSet<>();

        for (String req : extracted.requiredSkills()) {
            if (seenNames.add(req.toLowerCase(Locale.ROOT))) {
                records.add(matchSingleRequirement(req, JdRequirementType.REQUIRED, REQUIRED_WEIGHT, catalogSkills, evidence));
            }
        }
        for (String pref : extracted.preferredSkills()) {
            if (seenNames.add(pref.toLowerCase(Locale.ROOT))) {
                records.add(matchSingleRequirement(pref, JdRequirementType.PREFERRED, PREFERRED_WEIGHT, catalogSkills, evidence));
            }
        }
        return records;
    }

    private MatchedRequirementRecord matchSingleRequirement(
            String requirementName,
            JdRequirementType reqType,
            BigDecimal weight,
            List<Skill> catalogSkills,
            EvidenceSnapshot evidence) {
        Skill matchedSkill = resolvePlatformSkill(requirementName, catalogSkills);
        if (matchedSkill == null) {
            return new MatchedRequirementRecord(
                    requirementName,
                    reqType,
                    null,
                    SkillMatchStatus.NOT_YET_EVALUATED,
                    null,
                    weight,
                    BigDecimal.ZERO,
                    "No assessment tasks or verified evidence recorded for '" + requirementName + "' yet."
            );
        }

        SkillEvidenceRecord ev = evidence.latestEvidenceBySkill().get(matchedSkill.getId());
        if (ev == null) {
            SkillMatchStatus status = evidence.targetRoleSkillIds().contains(matchedSkill.getId())
                    ? SkillMatchStatus.UNTESTED
                    : SkillMatchStatus.NOT_YET_EVALUATED;
            String note = status == SkillMatchStatus.UNTESTED
                    ? "Mapped to platform skill '" + matchedSkill.getName() + "' in your role, but not yet assessed in a completed attempt."
                    : "Mapped to platform skill '" + matchedSkill.getName() + "', but you have not completed an assessment covering it yet.";
            return new MatchedRequirementRecord(
                    requirementName,
                    reqType,
                    matchedSkill,
                    status,
                    null,
                    weight,
                    BigDecimal.ZERO,
                    note
            );
        }

        SkillMatchStatus status = switch (ev.status()) {
            case DEMONSTRATED -> SkillMatchStatus.DEMONSTRATED;
            case NEEDS_IMPROVEMENT -> SkillMatchStatus.NEEDS_IMPROVEMENT;
            case UNTESTED -> SkillMatchStatus.UNTESTED;
        };

        BigDecimal earnedWeight = BigDecimal.ZERO;
        if (status == SkillMatchStatus.DEMONSTRATED || status == SkillMatchStatus.NEEDS_IMPROVEMENT) {
            earnedWeight = weight
                    .multiply(ev.percentage())
                    .divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
        }

        String note = switch (status) {
            case DEMONSTRATED -> String.format("Verified Demonstrated via %s Attempt #%d (%.0f%% assessment score on %s).",
                    ev.roleTitle(), ev.attemptNumber(), ev.percentage().doubleValue(), matchedSkill.getName());
            case NEEDS_IMPROVEMENT -> String.format("Assessed below Demonstrated threshold in %s Attempt #%d (%.0f%% on %s).",
                    ev.roleTitle(), ev.attemptNumber(), ev.percentage().doubleValue(), matchedSkill.getName());
            case UNTESTED, NOT_YET_EVALUATED -> String.format("Skipped / Untested in %s Attempt #%d (0%% verified evidence on %s).",
                    ev.roleTitle(), ev.attemptNumber(), matchedSkill.getName());
        };

        return new MatchedRequirementRecord(
                requirementName,
                reqType,
                matchedSkill,
                status,
                ev.percentage(),
                weight,
                earnedWeight,
                note
        );
    }

    private Skill resolvePlatformSkill(String requirementName, List<Skill> catalogSkills) {
        String norm = requirementName.trim().toLowerCase(Locale.ROOT);
        String aliasCode = CANONICAL_SKILL_ALIASES.get(norm);
        if (aliasCode != null) {
            for (Skill s : catalogSkills) {
                if (aliasCode.equalsIgnoreCase(s.getCode())) {
                    return s;
                }
            }
        }

        // Exact code or name match
        for (Skill s : catalogSkills) {
            if (s.getCode().equalsIgnoreCase(norm) || s.getName().equalsIgnoreCase(norm)) {
                return s;
            }
        }

        // Clean token/substring check (e.g. "PostgreSQL" -> SQL if alias hit, "Java 21" -> Java Fundamentals)
        for (Map.Entry<String, String> entry : CANONICAL_SKILL_ALIASES.entrySet()) {
            if (norm.contains(entry.getKey())) {
                for (Skill s : catalogSkills) {
                    if (entry.getValue().equalsIgnoreCase(s.getCode())) {
                        return s;
                    }
                }
            }
        }

        for (Skill s : catalogSkills) {
            String sLower = s.getName().toLowerCase(Locale.ROOT);
            if (sLower.contains(norm) || norm.contains(sLower)) {
                return s;
            }
        }
        return null;
    }

    private ScoreComputation computeTransparentScores(List<MatchedRequirementRecord> matches, EvidenceSnapshot evidence) {
        BigDecimal totalWeight = BigDecimal.ZERO;
        BigDecimal earnedWeight = BigDecimal.ZERO;
        int demonstratedCount = 0;

        for (MatchedRequirementRecord m : matches) {
            totalWeight = totalWeight.add(m.weight());
            earnedWeight = earnedWeight.add(m.weightedContribution());
            if (m.matchStatus() == SkillMatchStatus.DEMONSTRATED) {
                demonstratedCount++;
            }
        }

        BigDecimal jobReadiness = totalWeight.compareTo(BigDecimal.ZERO) > 0
                ? earnedWeight.multiply(BigDecimal.valueOf(100)).divide(totalWeight, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal coverage = !matches.isEmpty()
                ? BigDecimal.valueOf(demonstratedCount * 100.0 / matches.size()).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        AssessmentAttempt general = evidence.generalAttempt();
        BigDecimal generalScore = general != null ? general.getOverallScore() : null;
        String generalLabel = general != null ? general.getReadinessLabel() : "No general career assessment completed yet";
        String generalRoleTitle = general != null ? general.getRole().getTitle() : null;

        String formula = "Job Readiness = Sum(Requirement Weight * Verified Skill Score%) / Sum(Requirement Weights), where Required = 2.0x and Preferred = 1.0x (Untested / Not Yet Evaluated = 0%).";
        String breakdown = String.format(
                "Earned %.2f / %.2f weighted requirement points = %.1f%% job-specific readiness (%d of %d requirements Demonstrated = %.1f%% coverage). This score is specific to this posting's exact requirements and stays distinct from your general %s career readiness%s.",
                earnedWeight.doubleValue(),
                totalWeight.doubleValue(),
                jobReadiness.doubleValue(),
                demonstratedCount,
                matches.size(),
                coverage.doubleValue(),
                generalRoleTitle != null ? generalRoleTitle : "role",
                generalScore != null ? String.format(" (%.1f%%)", generalScore.doubleValue()) : ""
        );

        return new ScoreComputation(
                jobReadiness,
                classifyJobReadiness(jobReadiness),
                generalScore,
                generalLabel,
                generalRoleTitle,
                coverage,
                formula,
                breakdown
        );
    }

    private List<JobDescriptionDtos.JdRecommendationDto> buildPriorityRecommendations(
            List<MatchedRequirementRecord> matches) {
        List<JobDescriptionDtos.JdRecommendationDto> recs = new ArrayList<>();
        for (MatchedRequirementRecord m : matches) {
            String priority;
            String actionTitle;
            String rationale;

            if (m.matchStatus() == SkillMatchStatus.DEMONSTRATED) {
                priority = "LOW";
                actionTitle = "Maintain strength in " + m.skillName();
                rationale = "Already backed by Demonstrated assessment evidence (" + m.assessmentScorePercent().intValue() + "%). Focus on advanced role-specific scenarios.";
            } else if (m.matchStatus() == SkillMatchStatus.NEEDS_IMPROVEMENT) {
                priority = "HIGH";
                actionTitle = "Close assessment gap in " + m.skillName();
                rationale = "Scored " + m.assessmentScorePercent().intValue() + "% on assessment while this role lists it as " + m.requirementType() + ". Complete targeted drills and retake assessment.";
            } else if (m.requirementType() == JdRequirementType.REQUIRED) {
                priority = "HIGH";
                actionTitle = "Learn & verify required skill: " + m.skillName();
                rationale = "Listed as a REQUIRED qualification in the job description with no verified assessment evidence (" + m.matchStatus().name().replace('_', ' ') + ").";
            } else {
                priority = "MEDIUM";
                actionTitle = "Build baseline for preferred skill: " + m.skillName();
                rationale = "Listed as PREFERRED in the job description; completing a baseline module will boost competitiveness.";
            }

            recs.add(new JobDescriptionDtos.JdRecommendationDto(
                    m.skillName(), priority, m.matchStatus(), actionTitle, rationale));
        }

        recs.sort(Comparator.comparingInt(r -> priorityOrder(r.priority())));
        return recs;
    }

    private List<JobDescriptionDtos.RoadmapModificationSuggestionDto> buildRoadmapModificationSuggestions(
            Long userId,
            JobRole targetRole,
            List<MatchedRequirementRecord> matches) {
        Optional<LearningRoadmap> roadmapOpt = targetRole != null
                ? roadmapRepository.findTopByUserIdAndRoleIdAndCurrentTrueOrderByVersionNumberDesc(userId, targetRole.getId())
                : roadmapRepository.findTopByUserIdAndCurrentTrueOrderByCreatedAtDescIdDesc(userId);

        Map<Long, RoadmapModule> existingModulesBySkill = new HashMap<>();
        if (roadmapOpt.isPresent()) {
            for (RoadmapModule rm : roadmapModuleRepository.findByRoadmapIdOrderByModuleOrderAscIdAsc(roadmapOpt.get().getId())) {
                existingModulesBySkill.put(rm.getSkill().getId(), rm);
            }
        }

        List<JobDescriptionDtos.RoadmapModificationSuggestionDto> suggestions = new ArrayList<>();
        for (MatchedRequirementRecord m : matches) {
            RoadmapModule existing = m.matchedSkill() != null ? existingModulesBySkill.get(m.matchedSkill().getId()) : null;

            if (existing == null && m.matchStatus() == SkillMatchStatus.NOT_YET_EVALUATED) {
                suggestions.add(new JobDescriptionDtos.RoadmapModificationSuggestionDto(
                        "ADD_MISSING_SKILL",
                        m.skillName(),
                        m.requirementType() == JdRequirementType.REQUIRED ? "HIGH" : "MEDIUM",
                        "Not in your current roadmap. Add a practical learning & assessment module for " + m.skillName()
                                + " (" + m.requirementType() + " in this job posting)."
                ));
            } else if (existing != null && m.matchStatus() == SkillMatchStatus.NEEDS_IMPROVEMENT) {
                suggestions.add(new JobDescriptionDtos.RoadmapModificationSuggestionDto(
                        "PRIORITIZE_WEAK_SKILL",
                        m.skillName(),
                        "HIGH",
                        "Keep '" + existing.getTitle() + "' at HIGH priority — this position specifically requires " + m.skillName() + "."
                ));
            } else if (m.matchStatus() == SkillMatchStatus.UNTESTED) {
                suggestions.add(new JobDescriptionDtos.RoadmapModificationSuggestionDto(
                        "ASSESS_UNTESTED_SKILL",
                        m.skillName(),
                        m.requirementType() == JdRequirementType.REQUIRED ? "HIGH" : "MEDIUM",
                        "Complete diagnostic practice and assessment tasks for " + m.skillName() + " to replace untested status with verified evidence."
                ));
            } else if (m.matchStatus() == SkillMatchStatus.DEMONSTRATED) {
                suggestions.add(new JobDescriptionDtos.RoadmapModificationSuggestionDto(
                        "KEEP_DEMONSTRATED",
                        m.skillName(),
                        "LOW",
                        "Verified match (" + m.assessmentScorePercent().intValue() + "%). Keep optional advanced practice only."
                ));
            }
        }
        return suggestions;
    }

    private JobDescriptionDtos.JobDescriptionAnalysisResponse buildResponse(
            JobDescriptionAnalysis entity,
            JobDescriptionValidator.ExtractedJobDescription extracted,
            StoredComparisonPayload payload,
            List<JobDescriptionSkillMatch> matchEntities) {
        List<JobDescriptionDtos.SkillComparisonDto> comparisonDtos = new ArrayList<>();
        List<String> matchingDemonstrated = new ArrayList<>();
        List<String> weakSkills = new ArrayList<>();
        List<String> missingSkills = new ArrayList<>();

        int demoCount = 0;
        int needsImpCount = 0;
        int untestedCount = 0;
        int notEvalCount = 0;

        for (JobDescriptionSkillMatch sm : matchEntities) {
            BigDecimal contrib = BigDecimal.ZERO;
            if (sm.getAssessmentScorePercent() != null
                    && (sm.getMatchStatus() == SkillMatchStatus.DEMONSTRATED
                    || sm.getMatchStatus() == SkillMatchStatus.NEEDS_IMPROVEMENT)) {
                contrib = sm.getRequirementWeight()
                        .multiply(sm.getAssessmentScorePercent())
                        .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            }

            switch (sm.getMatchStatus()) {
                case DEMONSTRATED -> {
                    demoCount++;
                    matchingDemonstrated.add(sm.getSkillName());
                }
                case NEEDS_IMPROVEMENT -> {
                    needsImpCount++;
                    weakSkills.add(sm.getSkillName());
                }
                case UNTESTED -> {
                    untestedCount++;
                    missingSkills.add(sm.getSkillName());
                }
                case NOT_YET_EVALUATED -> {
                    notEvalCount++;
                    missingSkills.add(sm.getSkillName());
                }
            }

            comparisonDtos.add(new JobDescriptionDtos.SkillComparisonDto(
                    sm.getId(),
                    sm.getSkillName(),
                    sm.getRequirementType(),
                    sm.getMatchedSkill() != null ? sm.getMatchedSkill().getId() : null,
                    sm.getMatchedSkill() != null ? sm.getMatchedSkill().getCode() : null,
                    sm.getMatchedSkill() != null ? sm.getMatchedSkill().getName() : null,
                    sm.getMatchStatus(),
                    sm.getAssessmentScorePercent(),
                    sm.getRequirementWeight(),
                    contrib,
                    sm.getEvidenceNote()
            ));
        }

        return new JobDescriptionDtos.JobDescriptionAnalysisResponse(
                entity.getId(),
                entity.getTargetRole() != null ? entity.getTargetRole().getId() : null,
                entity.getTargetRole() != null ? entity.getTargetRole().getTitle() : null,
                entity.getJobTitle(),
                entity.getCompanyName(),
                entity.getExperienceExpectations(),
                entity.getOriginalDescription(),
                extracted.requiredSkills(),
                extracted.preferredSkills(),
                extracted.toolsAndTechnologies(),
                extracted.responsibilities(),
                entity.getJobReadinessScore(),
                payload.jobReadinessLabel() != null ? payload.jobReadinessLabel() : classifyJobReadiness(entity.getJobReadinessScore()),
                entity.getGeneralReadinessScore(),
                payload.generalReadinessLabel(),
                payload.generalRoleTitle(),
                entity.getRequirementCoveragePercent(),
                comparisonDtos.size(),
                demoCount,
                needsImpCount,
                untestedCount,
                notEvalCount,
                payload.calculationFormula(),
                payload.calculationBreakdown(),
                matchingDemonstrated,
                weakSkills,
                missingSkills,
                comparisonDtos,
                payload.priorityRecommendations(),
                payload.suggestedRoadmapModifications(),
                entity.getAnalysisSource(),
                entity.getCreatedAt()
        );
    }

    private JobRole resolveTargetRole(Long userId, Long targetRoleId) {
        if (targetRoleId == null) {
            return null;
        }
        JobRole role = jobRoleRepository.findById(targetRoleId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Target career role not found."));
        roleService.assertRoleAccessible(role, userId);
        return role;
    }

    private boolean isBareUrlOnly(String text) {
        String trimmed = text.trim();
        return !trimmed.contains(" ")
                && (trimmed.startsWith("http://") || trimmed.startsWith("https://"));
    }

    private String inferJobTitle(String rawText) {
        Matcher m1 = Pattern.compile(
                "(?i)(?:looking for|seeking|hiring)(?:\\s+(?:an?|the))?\\s+([A-Z][A-Za-z0-9/+&\\- ]{2,60}?)(?:\\s+(?:with|who|to|at|for|in)\\b|\\s*[,\\.]|$)")
                .matcher(rawText);
        if (m1.find()) {
            return m1.group(1).trim();
        }
        String firstLine = rawText.split("\\R")[0].trim();
        if (firstLine.length() >= 3 && firstLine.length() <= 80 && !firstLine.endsWith(".")) {
            return firstLine.replaceFirst("(?i)^job\\s*title\\s*:\\s*", "").trim();
        }
        return "Target Engineering Role";
    }

    private String inferCompanyName(String rawText) {
        Matcher m = Pattern.compile("(?i)(?:company\\s*:\\s*|join\\s+|at\\s+)([A-Z][A-Za-z0-9&.\\- ]{1,45})(?:,|\\.|\\s+is|\\s+looking|$)").matcher(rawText);
        if (m.find()) {
            String candidate = m.group(1).trim();
            if (!candidate.equalsIgnoreCase("Software") && !candidate.equalsIgnoreCase("Engineering")) {
                return candidate;
            }
        }
        return null;
    }

    private String inferExperience(String rawText) {
        Matcher yr = Pattern.compile("(?i)(\\d+\\s*(?:-|to|\\+)\\s*\\d*\\s*years?|\\d+\\+?\\s*years?)").matcher(rawText);
        if (yr.find()) {
            return yr.group(1).trim();
        }
        if (rawText.toLowerCase(Locale.ROOT).contains("intern")) {
            return "Internship / Entry-Level";
        }
        if (rawText.toLowerCase(Locale.ROOT).contains("senior")) {
            return "Senior Level";
        }
        return "Entry to Mid-Level / Not specified";
    }

    private int findFirstHeadingIndex(String lower, String... headings) {
        int best = -1;
        for (String h : headings) {
            int idx = lower.indexOf(h);
            if (idx > 0 && (best == -1 || idx < best)) {
                best = idx;
            }
        }
        return best;
    }

    private List<String> extractResponsibilities(String rawText) {
        List<String> lines = new ArrayList<>();
        for (String line : rawText.split("\\R")) {
            String trimmed = line.trim();
            if ((trimmed.startsWith("-") || trimmed.startsWith("•") || trimmed.startsWith("*")) && trimmed.length() > 15) {
                lines.add(trimmed.substring(1).trim());
                if (lines.size() >= 6) break;
            }
        }
        if (lines.isEmpty()) {
            lines.add("Design, implement, test, and maintain reliable software components matching stated role skills.");
        }
        return lines;
    }

    private String classifyJobReadiness(BigDecimal score) {
        if (score.compareTo(BigDecimal.valueOf(75)) >= 0) {
            return "Strong Fit for Position";
        }
        if (score.compareTo(BigDecimal.valueOf(50)) >= 0) {
            return "Partial Fit — Targeted Upskilling Needed";
        }
        return "Early Fit — Significant Skill Gaps";
    }

    private int priorityOrder(String priority) {
        return switch (priority) {
            case "HIGH" -> 0;
            case "MEDIUM" -> 1;
            default -> 2;
        };
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize job analysis JSON.", ex);
        }
    }

    private <T> T fromJson(String json, TypeReference<T> ref, T fallback) {
        try {
            if (json == null || json.isBlank()) return fallback;
            return objectMapper.readValue(json, ref);
        } catch (Exception ex) {
            return fallback;
        }
    }

    private static Map<String, String> buildAliasMap() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("java", "JAVA_FUNDAMENTALS");
        map.put("core java", "JAVA_FUNDAMENTALS");
        map.put("java fundamentals", "JAVA_FUNDAMENTALS");
        map.put("oop", "OOP");
        map.put("object-oriented programming", "OOP");
        map.put("object oriented programming", "OOP");
        map.put("sql", "SQL");
        map.put("postgresql", "SQL");
        map.put("postgres", "SQL");
        map.put("mysql", "SQL");
        map.put("relational databases", "SQL");
        map.put("data structures", "DATA_STRUCTURES");
        map.put("data structures & algorithms", "DATA_STRUCTURES");
        map.put("algorithms", "DATA_STRUCTURES");
        map.put("rest apis", "APIS_REST");
        map.put("rest api", "APIS_REST");
        map.put("restful apis", "APIS_REST");
        map.put("python", "PYTHON_FUNDAMENTALS");
        map.put("html/css/javascript", "WEB_FRONTEND");
        map.put("javascript", "WEB_FRONTEND");
        return map;
    }

    private static List<KeywordRule> buildDeterministicSkillRules() {
        return List.of(
                new KeywordRule("Java", Pattern.compile("(?i)\\bjava\\b"), true),
                new KeywordRule("OOP", Pattern.compile("(?i)\\b(oop|object[- ]oriented)\\b"), false),
                new KeywordRule("Spring Boot", Pattern.compile("(?i)\\bspring\\s*boot\\b|\\bspring\\b"), true),
                new KeywordRule("REST APIs", Pattern.compile("(?i)\\b(rest\\s*apis?|restful|web\\s*services)\\b"), false),
                new KeywordRule("PostgreSQL", Pattern.compile("(?i)\\b(postgresql|postgres)\\b"), true),
                new KeywordRule("SQL", Pattern.compile("(?i)\\bsql\\b|\\bmysql\\b|\\brelational\\s+database"), true),
                new KeywordRule("Data Structures", Pattern.compile("(?i)\\b(data\\s+structures|algorithms)\\b"), false),
                new KeywordRule("Git", Pattern.compile("(?i)\\bgit\\b|\\bgithub\\b"), true),
                new KeywordRule("Unit Testing", Pattern.compile("(?i)\\b(unit\\s*testing|junit|pytest|jest|automated\\s*testing)\\b"), false),
                new KeywordRule("Python", Pattern.compile("(?i)\\bpython\\b"), true),
                new KeywordRule("JavaScript", Pattern.compile("(?i)\\b(javascript|typescript)\\b"), true),
                new KeywordRule("React", Pattern.compile("(?i)\\breact\\b"), true),
                new KeywordRule("Docker", Pattern.compile("(?i)\\bdocker\\b"), true),
                new KeywordRule("Kubernetes", Pattern.compile("(?i)\\bkubernetes\\b|\\bk8s\\b"), true),
                new KeywordRule("AWS / Cloud", Pattern.compile("(?i)\\b(aws|azure|gcp|cloud)\\b"), true),
                new KeywordRule("Machine Learning", Pattern.compile("(?i)\\b(machine\\s+learning|scikit-learn|pytorch|tensorflow)\\b"), false),
                new KeywordRule("Statistics", Pattern.compile("(?i)\\b(statistics|probability)\\b"), false),
                new KeywordRule("Linux", Pattern.compile("(?i)\\blinux\\b"), true),
                new KeywordRule("CI/CD", Pattern.compile("(?i)\\bci/cd\\b|\\bjenkins\\b|\\bgithub actions\\b"), true)
        );
    }

    private record KeywordRule(String displayName, Pattern pattern, boolean tool) {}
    private record ExtractionResult(JobDescriptionValidator.ExtractedJobDescription extracted, String source) {}
    private record SkillEvidenceRecord(Skill skill, BigDecimal percentage, ProficiencyStatus status, String roleTitle, int attemptNumber) {}
    private record EvidenceSnapshot(
            Map<Long, SkillEvidenceRecord> latestEvidenceBySkill,
            Set<Long> targetRoleSkillIds,
            AssessmentAttempt generalAttempt
    ) {}
    private record MatchedRequirementRecord(
            String skillName,
            JdRequirementType requirementType,
            Skill matchedSkill,
            SkillMatchStatus matchStatus,
            BigDecimal assessmentScorePercent,
            BigDecimal weight,
            BigDecimal weightedContribution,
            String evidenceNote
    ) {}
    private record ScoreComputation(
            BigDecimal jobReadinessScore,
            String jobReadinessLabel,
            BigDecimal generalReadinessScore,
            String generalReadinessLabel,
            String generalRoleTitle,
            BigDecimal requirementCoveragePercent,
            String calculationFormula,
            String calculationBreakdown
    ) {}
    private record StoredComparisonPayload(
            String jobReadinessLabel,
            String generalReadinessLabel,
            String generalRoleTitle,
            String calculationFormula,
            String calculationBreakdown,
            List<JobDescriptionDtos.JdRecommendationDto> priorityRecommendations,
            List<JobDescriptionDtos.RoadmapModificationSuggestionDto> suggestedRoadmapModifications
    ) {}
}
