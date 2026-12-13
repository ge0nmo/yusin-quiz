package com.cpa.yusin.quiz.content;

import com.cpa.yusin.quiz.choice.domain.Choice;
import com.cpa.yusin.quiz.common.domain.ContentStatus;
import com.cpa.yusin.quiz.exam.domain.Exam;
import com.cpa.yusin.quiz.exam.infrastructure.ExamRepository;
import com.cpa.yusin.quiz.file.controller.port.FileService;
import com.cpa.yusin.quiz.problem.domain.Problem;
import com.cpa.yusin.quiz.problem.infrastructure.ProblemRepository;
import com.cpa.yusin.quiz.qualification.domain.QualificationExam;
import com.cpa.yusin.quiz.qualification.domain.QualificationExamCode;
import com.cpa.yusin.quiz.qualification.domain.QualificationExamSubject;
import com.cpa.yusin.quiz.qualification.infrastructure.QualificationExamRepository;
import com.cpa.yusin.quiz.qualification.infrastructure.QualificationExamSubjectRepository;
import com.cpa.yusin.quiz.subject.domain.Subject;
import com.cpa.yusin.quiz.subject.infrastructure.SubjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.filter.CharacterEncodingFilter;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 임시 v1 호환 엔드포인트가 v2 데이터로 옛 앱이 기대하는 모양을 내려주는지 확인한다.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "content.v1-compat.cache-seconds=0")
class ContentV1CompatIntegrationTest {
    private static final String BASE = "/api/v1/qualification-exams/{code}";

    @Autowired WebApplicationContext context;
    @Autowired QualificationExamRepository qualificationExamRepository;
    @Autowired QualificationExamSubjectRepository mappingRepository;
    @Autowired SubjectRepository subjectRepository;
    @Autowired ExamRepository examRepository;
    @Autowired ProblemRepository problemRepository;
    @MockBean FileService fileService;

    private MockMvc mockMvc;
    private Subject accounting;
    private Problem olderProblem;
    private Problem newerProblem;
    private Problem draftProblem;
    private Problem otherQualificationProblem;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(new CharacterEncodingFilter("UTF-8", true))
                .apply(springSecurity())
                .build();
        problemRepository.deleteAll();
        examRepository.deleteAll();
        mappingRepository.deleteAll();
        subjectRepository.deleteAll();
        qualificationExamRepository.deleteAll();

        QualificationExam appraiser = qualificationExamRepository.save(
                new QualificationExam(QualificationExamCode.APPRAISER, ContentStatus.PUBLISHED));
        accounting = subjectRepository.save(new Subject("회계학", ContentStatus.PUBLISHED));
        QualificationExamSubject mapping = mappingRepository.save(
                new QualificationExamSubject(appraiser, accounting, ContentStatus.PUBLISHED, 1));
        Exam exam2022 = examRepository.save(new Exam(appraiser, "2022년 1차", 2022, ContentStatus.PUBLISHED));
        Exam exam2025 = examRepository.save(new Exam(appraiser, "2025년 1차", 2025, ContentStatus.PUBLISHED));
        olderProblem = saveProblem(exam2022, mapping, 41, "오래된 문제", ContentStatus.PUBLISHED);
        newerProblem = saveProblem(exam2025, mapping, 56, "새 문제", ContentStatus.PUBLISHED);
        draftProblem = saveProblem(exam2025, mapping, 57, "작성 중 문제", ContentStatus.DRAFT);

        QualificationExam cpa = qualificationExamRepository.save(
                new QualificationExam(QualificationExamCode.CPA, ContentStatus.PUBLISHED));
        Subject cost = subjectRepository.save(new Subject("원가회계", ContentStatus.PUBLISHED));
        QualificationExamSubject cpaMapping = mappingRepository.save(
                new QualificationExamSubject(cpa, cost, ContentStatus.PUBLISHED, 1));
        Exam cpaExam = examRepository.save(new Exam(cpa, "2025년 1차", 2025, ContentStatus.PUBLISHED));
        otherQualificationProblem = saveProblem(cpaExam, cpaMapping, 1, "다른 자격시험 문제", ContentStatus.PUBLISHED);
    }

    @Test
    void subjectsKeepTheV1ShapeAndCountOnlyPublishedProblems() throws Exception {
        mockMvc.perform(get(BASE + "/subjects", "APPRAISER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].id").value(accounting.getId()))
                .andExpect(jsonPath("$.data[0].name").value("회계학"))
                .andExpect(jsonPath("$.data[0].problemCount").value(2));
    }

    @Test
    void problemsKeepTheV1ShapeInBackendOrderWithoutAnswersOrChoiceImages() throws Exception {
        mockMvc.perform(get(BASE + "/subjects/{subjectId}/problems", "APPRAISER", accounting.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].id").value(newerProblem.getId()))
                .andExpect(jsonPath("$.data[1].id").value(olderProblem.getId()))
                .andExpect(jsonPath("$.data[0].number").value(56))
                .andExpect(jsonPath("$.data[0].exam.year").value(2025))
                .andExpect(jsonPath("$.data[0].content[0].text").value("새 문제"))
                .andExpect(jsonPath("$.data[0].choices", hasSize(5)))
                .andExpect(jsonPath("$.data[0].choices[0].number").value(1))
                .andExpect(jsonPath("$.data[0].choices[0].content").value("보기 1"))
                .andExpect(jsonPath("$.data[0].choices[0].imageUrl").doesNotExist())
                .andExpect(jsonPath("$.data[0].choices[0].answer").doesNotExist())
                .andExpect(jsonPath("$.data[0].correctChoiceIds").doesNotExist())
                .andExpect(jsonPath("$.data[0].explanation").doesNotExist());
    }

    @Test
    void unknownSubjectOrQualificationIsNotFound() throws Exception {
        mockMvc.perform(get(BASE + "/subjects/{subjectId}/problems", "APPRAISER", 999_999))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(BASE + "/subjects", "UNKNOWN"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("QUALIFICATION_EXAM_NOT_FOUND"));
    }

    @Test
    void checkGradesChoicesFromV2Answers() throws Exception {
        Choice correct = choice(newerProblem, true);
        Choice wrong = choice(newerProblem, false);

        mockMvc.perform(post(BASE + "/problems/{problemId}/check", "APPRAISER", newerProblem.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"selectedChoiceId\":" + correct.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.correct").value(true));
        mockMvc.perform(post(BASE + "/problems/{problemId}/check", "APPRAISER", newerProblem.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"selectedChoiceId\":" + wrong.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.correct").value(false));
    }

    @Test
    void checkRejectsChoicesFromOtherProblemsAndHiddenProblems() throws Exception {
        Choice foreign = choice(olderProblem, true);
        mockMvc.perform(post(BASE + "/problems/{problemId}/check", "APPRAISER", newerProblem.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"selectedChoiceId\":" + foreign.getId() + "}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CHOICE_NOT_FOUND"));

        for (Problem hidden : List.of(draftProblem, otherQualificationProblem)) {
            mockMvc.perform(post(BASE + "/problems/{problemId}/check", "APPRAISER", hidden.getId())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"selectedChoiceId\":" + choice(hidden, true).getId() + "}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("PROBLEM_NOT_FOUND"));
        }
    }

    @Test
    void solutionsReturnCorrectChoicesAndExplanationsInChoiceOrder() throws Exception {
        Choice correct = choice(newerProblem, true);

        mockMvc.perform(post(BASE + "/solutions", "APPRAISER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"problemIds\":[" + newerProblem.getId() + "," + olderProblem.getId() + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].problemId").value(newerProblem.getId()))
                .andExpect(jsonPath("$.data[0].correctChoiceIds[0]").value(correct.getId()))
                .andExpect(jsonPath("$.data[0].explanation[0].text").value("종합 해설"))
                .andExpect(jsonPath("$.data[0].choices", hasSize(5)))
                .andExpect(jsonPath("$.data[0].choices[1].choiceId").value(correct.getId()))
                .andExpect(jsonPath("$.data[0].choices[1].explanation[0].text").value("정답 해설"))
                .andExpect(jsonPath("$.data[0].choices[0].explanation", hasSize(0)))
                .andExpect(jsonPath("$.data[1].problemId").value(olderProblem.getId()));
    }

    @Test
    void solutionsRejectInvalidRequests() throws Exception {
        String tooMany = "{\"problemIds\":[1,2,3,4,5,6]}";
        String duplicated = "{\"problemIds\":[" + newerProblem.getId() + "," + newerProblem.getId() + "]}";
        for (String body : List.of(tooMany, duplicated, "{\"problemIds\":[]}")) {
            mockMvc.perform(post(BASE + "/solutions", "APPRAISER")
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(post(BASE + "/solutions", "APPRAISER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"problemIds\":[" + draftProblem.getId() + "]}"))
                .andExpect(status().isNotFound());
    }

    private Choice choice(Problem problem, boolean answer) {
        return problemRepository.findDetailById(problem.getId()).orElseThrow().getChoices().stream()
                .filter(candidate -> candidate.isAnswer() == answer)
                .findFirst().orElseThrow();
    }

    private Problem saveProblem(Exam exam, QualificationExamSubject mapping, int number, String text,
                                ContentStatus status) {
        Problem problem = new Problem(exam, mapping, number, status,
                List.of(Map.of("type", "text", "text", text)),
                List.of(Map.of("type", "text", "text", "종합 해설")));
        problem.replaceChoices(List.of(
                new Choice(1, "보기 1", false, List.of()),
                new Choice(2, "보기 2", true, List.of(Map.of("type", "text", "text", "정답 해설"))),
                new Choice(3, "보기 3", false, List.of()),
                new Choice(4, "보기 4", false, List.of()),
                new Choice(5, "보기 5", false, List.of())
        ));
        return problemRepository.saveAndFlush(problem);
    }
}
