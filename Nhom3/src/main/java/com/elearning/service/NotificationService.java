package com.elearning.service;

import com.elearning.dto.NotificationDto;
import com.elearning.exception.AccessDeniedException;
import com.elearning.model.Course;
import com.elearning.model.Notification;
import com.elearning.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final CourseService courseService;

    public Notification createNotification(Long courseId, NotificationDto.CreateRequest request, String teacherUsername) {
        Course course = courseService.getCourseById(courseId);
        verifyTeacherOwnership(course, teacherUsername);

        Notification notification = Notification.builder()
                .title(request.getTitle())
                .content(request.getContent())
                .course(course)
                .teacher(course.getTeacher())
                .build();

        Notification saved = notificationRepository.save(notification);
        log.info("Teacher {} đã gửi thông báo '{}' cho khóa học '{}'",
                teacherUsername, saved.getTitle(), course.getTitle());
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Notification> getNotificationsByCourse(Long courseId) {
        return notificationRepository.findByCourseIdOrderByCreatedAtDesc(courseId);
    }

    @Transactional(readOnly = true)
    public long getNotificationCountByCourse(Long courseId) {
        return notificationRepository.countByCourseId(courseId);
    }

    private void verifyTeacherOwnership(Course course, String username) {
        if (!course.getTeacher().getUsername().equals(username)) {
            throw new AccessDeniedException("Bạn không có quyền quản lý khóa học này!");
        }
    }
}
