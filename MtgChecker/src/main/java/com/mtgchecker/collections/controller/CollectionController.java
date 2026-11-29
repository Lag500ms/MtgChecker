package com.mtgchecker.collections.controller;

import com.mtgchecker.collections.dto.request.AddCollectionCardRequest;
import com.mtgchecker.collections.dto.request.CreateCollectionRequest;
import com.mtgchecker.collections.dto.request.UpdateCollectionCardRequest;
import com.mtgchecker.collections.dto.response.CollectionCardResponse;
import com.mtgchecker.collections.dto.response.CollectionSummaryResponse;
import com.mtgchecker.collections.dto.response.UserCollectionResponse;
import com.mtgchecker.collections.service.ICollectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/collections")
@RequiredArgsConstructor
@Tag(name = "Collections", description = "User collections and their card printings")
@SecurityRequirement(name = "Bearer Authentication")
public class CollectionController {

    private final ICollectionService collectionService;

    @GetMapping
    @Operation(summary = "List collections owned by the authenticated user")
    public ResponseEntity<List<UserCollectionResponse>> findCollections() {
        return ResponseEntity.ok(collectionService.findCollections());
    }

    @PostMapping
    @Operation(summary = "Create a named collection")
    public ResponseEntity<UserCollectionResponse> createCollection(
            @Valid @RequestBody CreateCollectionRequest request
    ) {
        return ResponseEntity.ok(collectionService.createCollection(request));
    }

    @DeleteMapping("/{collectionId}")
    @Operation(summary = "Delete a collection and its cards")
    public ResponseEntity<Void> deleteCollection(@PathVariable String collectionId) {
        collectionService.deleteCollection(collectionId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{collectionId}/summary")
    @Operation(summary = "Get a collection summary and its printing rows")
    public ResponseEntity<CollectionSummaryResponse> getSummary(@PathVariable String collectionId) {
        return ResponseEntity.ok(collectionService.getSummary(collectionId));
    }

    @GetMapping("/{collectionId}/cards")
    @Operation(summary = "List printings and quantities in a collection")
    public ResponseEntity<List<CollectionCardResponse>> findAll(@PathVariable String collectionId) {
        return ResponseEntity.ok(collectionService.findAll(collectionId));
    }

    @PostMapping("/{collectionId}/cards")
    @Operation(summary = "Add a printing or increase its quantity in a collection")
    public ResponseEntity<CollectionCardResponse> add(
            @PathVariable String collectionId,
            @Valid @RequestBody AddCollectionCardRequest request
    ) {
        return ResponseEntity.ok(collectionService.add(collectionId, request));
    }

    @PutMapping("/{collectionId}/cards/{cardId}")
    @Operation(summary = "Update quantity and ownership details for a printing")
    public ResponseEntity<CollectionCardResponse> updateQuantity(
            @PathVariable String collectionId,
            @PathVariable String cardId,
            @Valid @RequestBody UpdateCollectionCardRequest request
    ) {
        return ResponseEntity.ok(collectionService.updateQuantity(collectionId, cardId, request));
    }

    @DeleteMapping("/{collectionId}/cards/{cardId}")
    @Operation(summary = "Remove a printing from a collection")
    public ResponseEntity<Void> delete(@PathVariable String collectionId, @PathVariable String cardId) {
        collectionService.delete(collectionId, cardId);
        return ResponseEntity.noContent().build();
    }
}
