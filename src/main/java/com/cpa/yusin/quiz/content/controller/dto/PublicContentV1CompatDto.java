package com.cpa.yusin.quiz.content.controller.dto;

import java.util.List;
import java.util.Map;

/**
 * 임시 v1 호환 응답. 스토어에 배포된 옛 앱의 내장 JS가 첫 실행에 쓰는 모양과 같다.
 * 새 앱이 스토어에 퍼지면 {@link com.cpa.yusin.quiz.content.controller.PublicContentV1CompatController}와 함께 지운다.
 */
public final class PublicContentV1CompatDto {
    private PublicContentV1CompatDto() {}

    public record SubjectResponse(Long id, String name, long problemCount) {}
    public record ExamResponse(Long id, String name, int year) {}
    public record ChoiceResponse(Long id, int number, String content) {}
    public record ProblemResponse(Long id, int number, List<Map<String, Object>> content,
                                  ExamResponse exam, List<ChoiceResponse> choices) {}
    public record CheckRequest(Long selectedChoiceId) {}
    public record CheckResponse(boolean correct) {}
    public record SolutionsRequest(List<Long> problemIds) {}
    public record ChoiceSolutionResponse(Long choiceId, List<Map<String, Object>> explanation) {}
    public record SolutionResponse(Long problemId, List<Long> correctChoiceIds,
                                   List<Map<String, Object>> explanation,
                                   List<ChoiceSolutionResponse> choices) {}
}
