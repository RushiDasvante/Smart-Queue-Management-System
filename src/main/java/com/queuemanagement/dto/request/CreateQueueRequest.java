package com.queuemanagement.dto.request;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateQueueRequest {

    @NotBlank(message = "Queue name is required")
    @Size(max = 150, message = "Name must not exceed 150 characters")
    private String name;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    @Min(value = 1,  message = "Average service time must be at least 1 minute")
    @Max(value = 120, message = "Average service time must not exceed 120 minutes")
    private Integer avgServiceTimeMinutes = 5;
}