package com.mtgchecker.collections.repository;

import com.mtgchecker.collections.entity.CollectionSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;

@Repository
public interface CollectionSnapshotRepository extends JpaRepository<CollectionSnapshot, String> {

    Optional<CollectionSnapshot> findByCollectionIdAndSnapshotDate(String collectionId, LocalDate snapshotDate);

    Optional<CollectionSnapshot> findTopByCollectionIdAndSnapshotDateLessThanEqualOrderBySnapshotDateDesc(
            String collectionId, LocalDate snapshotDate);
}
