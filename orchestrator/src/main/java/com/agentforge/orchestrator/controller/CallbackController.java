package com.agentforge.orchestrator.controller;

import com.agentforge.orchestrator.service.TaskService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/callbacks")
@RequiredArgsConstructor
public class CallbackController {

    private final TaskService taskService;

    @PostMapping("/tasks/{taskId}/complete")
    public ResponseEntity<Void> taskComplete(
            @PathVariable UUID taskId,
            @RequestBody(required = false) TaskCallbackRequest request) {

        boolean success = request == null || request.getSuccess() == null || request.getSuccess();
        String output = "{}";

        if (request != null && request.getOutput() != null) {
            output = serialize(request.getOutput());
        }

        if (request != null && Boolean.TRUE.equals(request.getApprovalRequired())) {
            taskService.handleTaskApprovalRequest(taskId, request.getApprovalDetails());
        } else {
            taskService.handleTaskCompletion(taskId, output, success);
        }

        return ResponseEntity.ok().build();
    }

    private String serialize(Object obj) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(obj);
        } catch (Exception e) {
            return "{}";
        }
    }

    @Data
    public static class TaskCallbackRequest {
        private Boolean success;
        private Map<String, Object> output;
        private Boolean approvalRequired;
        private String approvalDetails;
    }
}