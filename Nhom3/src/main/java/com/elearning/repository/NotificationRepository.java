package com.elearning.repository;

import com.elearning.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByCourseIdOrderByCreatedAtDesc(Long courseId);

    long countByCourseId(Long courseId);

    @Modifying
    @Query("DELETE FROM Notification n WHERE n.course.id = :courseId")
    void deleteByCourseId(@Param("courseId") Long courseId);
}
