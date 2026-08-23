package io.audita.infrastructure.persistence.repository;

import io.audita.domain.model.UserStatus;
import io.audita.infrastructure.persistence.entity.GroupMemberEntity;
import io.audita.infrastructure.persistence.entity.GroupMemberId;
import io.audita.infrastructure.persistence.entity.UserEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface GroupMemberRepository extends JpaRepository<GroupMemberEntity, GroupMemberId> {

    @EntityGraph(attributePaths = { "user", "user.role", "user.roles" })
    @Query("SELECT m FROM GroupMemberEntity m WHERE m.group.id = :groupId")
    Page<GroupMemberEntity> findByGroupId(@Param("groupId") UUID groupId, Pageable pageable);

    @Query("SELECT m FROM GroupMemberEntity m WHERE m.user.id = :userId")
    List<GroupMemberEntity> findByUserId(@Param("userId") UUID userId);

    @Query("SELECT DISTINCT m.user FROM GroupMemberEntity m WHERE m.group.id IN :groupIds AND m.user.status = :status")
    List<UserEntity> findDistinctUsersByGroupIdInAndUserStatus(@Param("groupIds") List<UUID> groupIds,
            @Param("status") UserStatus status);

    boolean existsByGroupIdAndUserId(UUID groupId, UUID userId);

    @Query("SELECT CASE WHEN COUNT(gm) > 0 THEN true ELSE false END FROM GroupMemberEntity gm WHERE gm.group.id IN :groupIds AND gm.user.id = :userId")
    boolean existsByGroupIdInAndUserId(@Param("groupIds") List<UUID> groupIds, @Param("userId") UUID userId);

    void deleteByGroupIdAndUserId(UUID groupId, UUID userId);

    long countByGroupId(UUID groupId);

    @Query("SELECT m FROM GroupMemberEntity m WHERE m.group.id = :groupId")
    List<GroupMemberEntity> findAllByGroupId(@Param("groupId") UUID groupId);

    @Modifying
    @Query("DELETE FROM GroupMemberEntity gm WHERE gm.isSample = true")
    long deleteByIsSampleTrue();

    @Query("SELECT COUNT(gm) FROM GroupMemberEntity gm WHERE gm.isSample = true")
    long countByIsSampleTrue();
}
