package com.cpa.yusin.quiz.content.service;

import com.cpa.yusin.quiz.common.service.ClockHolder;
import com.cpa.yusin.quiz.content.controller.dto.PublicContentV1CompatDto.*;
import com.cpa.yusin.quiz.content.controller.dto.PublicContentV2Dto;
import com.cpa.yusin.quiz.global.exception.ContentException;
import com.cpa.yusin.quiz.global.exception.ExceptionMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * 임시 v1 호환 서비스. 옛 앱(내장 JS)은 첫 실행에 v1 subjects/problems/check/solutions를 부른다.
 * 별도 쿼리 없이 v2 스냅샷({@link PublicContentV2Service})을 v1 모양으로 바꿔 돌려주므로
 * 문제를 고치면 v1과 v2가 같은 데이터로 바뀐다.
 * <p>
 * 답마다 부르는 check가 매번 전체 스냅샷을 만들지 않도록 짧게 메모리에 둔다.
 * 그림 보기는 v1에 없는 필드라 내려주지 않는다.
 * </p>
 */
@Service
public class PublicContentV1CompatService {
    private static final int MAX_SOLUTION_PROBLEMS = 5;

    private final PublicContentV2Service v2;
    private final ClockHolder clockHolder;
    private final long cacheMillis;
    private final Map<String, Cached<PublicContentV2Dto.ContentResponse>> contents = new ConcurrentHashMap<>();
    private final Map<String, Cached<PublicContentV2Dto.ExplanationsResponse>> explanations = new ConcurrentHashMap<>();

    public PublicContentV1CompatService(PublicContentV2Service v2, ClockHolder clockHolder,
                                        @Value("${content.v1-compat.cache-seconds:30}") long cacheSeconds) {
        this.v2 = v2;
        this.clockHolder = clockHolder;
        this.cacheMillis = cacheSeconds * 1000;
    }

    private record Cached<T>(long loadedAt, T value) {}

    public List<SubjectResponse> getSubjects(String code) {
        return content(code).subjects().stream()
                .map(subject -> new SubjectResponse(subject.id(), subject.name(), subject.problemCount()))
                .toList();
    }

    public List<ProblemResponse> getProblems(String code, Long subjectId) {
        return content(code).subjects().stream()
                .filter(subject -> subject.id().equals(subjectId))
                .findFirst()
                .orElseThrow(() -> new ContentException(ExceptionMessage.SUBJECT_NOT_FOUND))
                .problems().stream()
                .map(this::toProblemResponse)
                .toList();
    }

    public CheckResponse check(String code, Long problemId, CheckRequest request) {
        PublicContentV2Dto.ProblemContentResponse problem = findProblem(code, problemId);
        if (request == null || request.selectedChoiceId() == null
                || problem.choices().stream().noneMatch(choice -> choice.id().equals(request.selectedChoiceId()))) {
            throw new ContentException(ExceptionMessage.CHOICE_NOT_FOUND);
        }
        return new CheckResponse(problem.correctChoiceIds().contains(request.selectedChoiceId()));
    }

    public List<SolutionResponse> getSolutions(String code, SolutionsRequest request) {
        if (request == null || request.problemIds() == null || request.problemIds().isEmpty()
                || request.problemIds().size() > MAX_SOLUTION_PROBLEMS
                || request.problemIds().stream().anyMatch(Objects::isNull)
                || request.problemIds().stream().distinct().count() != request.problemIds().size()) {
            throw new ContentException(ExceptionMessage.INVALID_DATA);
        }
        Map<Long, PublicContentV2Dto.ProblemExplanationResponse> byProblem = new HashMap<>();
        cached(explanations, code, () -> v2.getExplanations(code, null).body())
                .problems().forEach(item -> byProblem.put(item.problemId(), item));
        return request.problemIds().stream().map(id -> toSolutionResponse(findProblem(code, id), byProblem.get(id))).toList();
    }

    private ProblemResponse toProblemResponse(PublicContentV2Dto.ProblemContentResponse problem) {
        List<ChoiceResponse> choices = problem.choices().stream()
                .sorted(Comparator.comparingInt(PublicContentV2Dto.ChoiceResponse::number))
                .map(choice -> new ChoiceResponse(choice.id(), choice.number(), choice.content()))
                .toList();
        PublicContentV2Dto.ExamResponse exam = problem.exam();
        return new ProblemResponse(problem.id(), problem.number(), problem.content(),
                new ExamResponse(exam.id(), exam.name(), exam.year()), choices);
    }

    private SolutionResponse toSolutionResponse(PublicContentV2Dto.ProblemContentResponse problem,
                                                PublicContentV2Dto.ProblemExplanationResponse explanation) {
        Map<Long, List<Map<String, Object>>> choiceExplanations = new HashMap<>();
        if (explanation != null) {
            explanation.choices().forEach(choice -> choiceExplanations.put(choice.choiceId(), choice.explanation()));
        }
        List<ChoiceSolutionResponse> choices = problem.choices().stream()
                .sorted(Comparator.comparingInt(PublicContentV2Dto.ChoiceResponse::number))
                .map(choice -> new ChoiceSolutionResponse(choice.id(),
                        choiceExplanations.getOrDefault(choice.id(), List.of())))
                .toList();
        return new SolutionResponse(problem.id(), problem.correctChoiceIds(),
                explanation == null ? List.of() : explanation.explanation(), choices);
    }

    private PublicContentV2Dto.ProblemContentResponse findProblem(String code, Long problemId) {
        return content(code).subjects().stream()
                .flatMap(subject -> subject.problems().stream())
                .filter(problem -> problem.id().equals(problemId))
                .findFirst()
                .orElseThrow(() -> new ContentException(ExceptionMessage.PROBLEM_NOT_FOUND));
    }

    private PublicContentV2Dto.ContentResponse content(String code) {
        return cached(contents, code, () -> v2.getContent(code, null).body());
    }

    private <T> T cached(Map<String, Cached<T>> store, String code, Supplier<T> loader) {
        long now = clockHolder.getCurrentTime();
        Cached<T> hit = store.get(code);
        if (hit != null && now - hit.loadedAt() < cacheMillis) {
            return hit.value();
        }
        // 알 수 없는 자격시험 코드는 v2가 예외를 던져 여기서 캐시되지 않는다.
        T value = loader.get();
        store.put(code, new Cached<>(now, value));
        return value;
    }
}
