package com.cpa.yusin.quiz.content.controller;

import com.cpa.yusin.quiz.common.controller.dto.response.GlobalResponse;
import com.cpa.yusin.quiz.content.controller.dto.PublicContentV1CompatDto.*;
import com.cpa.yusin.quiz.content.service.PublicContentV1CompatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 임시 v1 호환 엔드포인트. 새 스토어 빌드가 퍼지기 전에 설치한 옛 앱의 첫 실행(내장 JS)이 아직 이 경로를 부른다.
 * 새 앱은 v2만 쓰고, 옛 앱도 OTA를 받아 다시 켜면 v2를 쓴다. 새 앱이 퍼지면 이 컨트롤러와 서비스·DTO를 지운다.
 */
@Deprecated
@RestController
@RequestMapping("/api/v1/qualification-exams/{code}")
@RequiredArgsConstructor
public class PublicContentV1CompatController {
    private final PublicContentV1CompatService contentService;

    @GetMapping("/subjects")
    public GlobalResponse<List<SubjectResponse>> getSubjects(@PathVariable String code) {
        return GlobalResponse.success(contentService.getSubjects(code));
    }

    @GetMapping("/subjects/{subjectId}/problems")
    public GlobalResponse<List<ProblemResponse>> getProblems(@PathVariable String code,
                                                              @PathVariable Long subjectId) {
        return GlobalResponse.success(contentService.getProblems(code, subjectId));
    }

    @PostMapping("/problems/{problemId}/check")
    public GlobalResponse<CheckResponse> check(@PathVariable String code, @PathVariable Long problemId,
                                                @Valid @RequestBody CheckRequest request) {
        return GlobalResponse.success(contentService.check(code, problemId, request));
    }

    @PostMapping("/solutions")
    public GlobalResponse<List<SolutionResponse>> getSolutions(@PathVariable String code,
                                                                @Valid @RequestBody SolutionsRequest request) {
        return GlobalResponse.success(contentService.getSolutions(code, request));
    }
}
