package com.mtgchecker.collections.service;

import com.mtgchecker.collections.dto.request.AddCollectionCardRequest;
import com.mtgchecker.collections.dto.request.UpdateCollectionCardRequest;
import com.mtgchecker.collections.dto.response.CollectionSummaryResponse;
import com.mtgchecker.collections.dto.response.CollectionCardResponse;
import com.mtgchecker.collections.dto.request.CreateCollectionRequest;
import com.mtgchecker.collections.dto.response.UserCollectionResponse;

import java.util.List;

public interface ICollectionService {

    List<UserCollectionResponse> findCollections();

    UserCollectionResponse createCollection(CreateCollectionRequest request);

    void deleteCollection(String collectionId);

    CollectionSummaryResponse getSummary(String collectionId);

    CollectionCardResponse add(String collectionId, AddCollectionCardRequest request);

    List<CollectionCardResponse> findAll(String collectionId);

    CollectionCardResponse updateQuantity(String collectionId, String id, UpdateCollectionCardRequest request);

    void delete(String collectionId, String id);
}
