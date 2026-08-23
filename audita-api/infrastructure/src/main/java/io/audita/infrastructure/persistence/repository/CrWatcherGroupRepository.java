package io.audita.infrastructure.persistence.repository;

import io.audita.infrastructure.persistence.entity.CrWatcherGroupEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CrWatcherGroupRepository extends JpaRepository<CrWatcherGroupEntity, UUID> {

    List<CrWatcherGroupEntity> findByChangeRequestId(UUID changeRequestId);

    Optional<CrWatcherGroupEntity> findByChangeRequestIdAndGroupId(UUID changeRequestId, UUID groupId);

    boolean existsByChangeRequestIdAndGroupId(UUID changeRequestId, UUID groupId);

    @Query("SELECT wg.group.id FROM CrWatcherGroupEntity wg WHERE wg.changeRequest.id = :crId")
    List<UUID> findGroupIdsByChangeRequestId(@Param("crId") UUID crId);

    void deleteByChangeRequestId(UUID changeRequestId);

    long deleteByIsSampleTrue();

    long countByIsSampleTrue();
}