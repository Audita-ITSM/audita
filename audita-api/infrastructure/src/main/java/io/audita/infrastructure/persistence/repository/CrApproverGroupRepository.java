package io.audita.infrastructure.persistence.repository;

import io.audita.infrastructure.persistence.entity.CrApproverGroupEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CrApproverGroupRepository extends JpaRepository<CrApproverGroupEntity, UUID> {

    List<CrApproverGroupEntity> findByChangeRequestId(UUID changeRequestId);

    Optional<CrApproverGroupEntity> findByChangeRequestIdAndGroupId(UUID changeRequestId, UUID groupId);

    boolean existsByChangeRequestIdAndGroupId(UUID changeRequestId, UUID groupId);

    @Query("SELECT ag.group.id FROM CrApproverGroupEntity ag WHERE ag.changeRequest.id = :crId")
    List<UUID> findGroupIdsByChangeRequestId(@Param("crId") UUID crId);

    void deleteByChangeRequestId(UUID changeRequestId);

    long deleteByIsSampleTrue();

    long countByIsSampleTrue();
}