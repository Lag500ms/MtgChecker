package com.mtgchecker.collections.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCollectionCardRequest {

    @NotNull(message = "Quantity is required")
    @Min(value = 1, message = "Quantity must be at least 1")
    private Integer quantity;

    private String condition;

    private String acquiredPriceUsd;

    private String storageLocation;

    public UpdateCollectionCardRequest(Integer quantity) {
        this.quantity = quantity;
    }
}
