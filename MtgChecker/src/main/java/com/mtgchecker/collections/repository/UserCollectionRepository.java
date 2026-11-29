package com.mtgchecker.collections.repository;

import com.mtgchecker.collections.entity.UserCollection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserCollectionRepository extends JpaRepository<UserCollection, String> {

    List<UserCollection> findByAccountIdOrderByNameAsc(String accountId);

    Optional<UserCollection> findByIdAndAccountId(String id, String accountId);

    boolean existsByAccountIdAndNameIgnoreCase(String accountId, String name);
}
