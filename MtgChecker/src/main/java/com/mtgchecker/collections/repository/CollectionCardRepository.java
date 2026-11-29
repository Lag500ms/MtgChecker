package com.mtgchecker.collections.repository;

import com.mtgchecker.collections.entity.CollectionCard;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CollectionCardRepository extends JpaRepository<CollectionCard, String> {

    Optional<CollectionCard> findByCollectionIdAndScryfallIdAndFinish(String collectionId, String scryfallId, String finish);

    List<CollectionCard> findByCollectionIdOrderByNameAscSetCodeAsc(String collectionId);

    Optional<CollectionCard> findByIdAndCollectionId(String id, String collectionId);

    boolean existsByIdAndCollectionId(String id, String collectionId);
}
