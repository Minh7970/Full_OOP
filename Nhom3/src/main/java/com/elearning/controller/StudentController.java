package com.elearning.controller;

import com.elearning.model.Course;
import com.elearning.model.Enrollment;
import com.elearning.model.Lesson;
import com.elearning.model.Notification;
import com.elearning.model.User;
import com.elearning.service.CourseService;
import com.elearning.service.EnrollmentService;
import com.elearning.service.LessonService;
import com.elearning.service.NotificationService;
import com.elearning.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Controller
@RequestMapping("/student")
@PreAuthorize("hasRole('STUDENT')")
@RequiredArgsConstructor
public class StudentController {

    private final CourseService courseService;
    private final EnrollmentService enrollmentService;
    private final LessonService lessonService;
    private final UserService userService;
    private final NotificationService notificationService;

    // ==================== DASHBOARD ====================

    @GetMapping("/dashboard")
    @Transactional(readOnly = true)
    public String dashboard(@AuthenticationPrincipal UserDetails ud, Model model) {
        List<Enrollment> enrollments = enrollmentService.getStudentEnrollments(ud.getUsername());
        model.addAttribute("enrollments", enrollments);
        model.addAttribute("totalEnrolled", enrollments.size());
        long completed = enrollments.stream()
                .filter(e -> e.getStatus() == Enrollment.Status.COMPLETED).count();
        model.addAttribute("totalCompleted", completed);
        return "student/dashboard";
    }

    // ==================== TÌM KIẾM & XEM KHÓA HỌC ====================

    @GetMapping("/courses")
    @Transactional(readOnly = true)
    public String exploreCourses(@AuthenticationPrincipal UserDetails ud,
                                 @RequestParam(required = false) String keyword,
                                 Model model) {
        User student = userService.getUserByUsername(ud.getUsername());
        List<Course> courses = courseService.getAvailableCoursesForStudent(student.getId(), keyword);
        model.addAttribute("courses", courses);
        model.addAttribute("keyword", keyword);
        return "student/courses/explore";
    }

    @GetMapping("/courses/{id}")
    @Transactional(readOnly = true)
    public String viewCourse(@PathVariable Long id,
                             @AuthenticationPrincipal UserDetails ud,
                             Model model) {
        Course course = courseService.getCourseById(id);
        User student = userService.getUserByUsername(ud.getUsername());
        boolean isEnrolled = enrollmentService.isEnrolled(student.getId(), id);
        List<Lesson> lessons = isEnrolled
                ? lessonService.getLessonsByCourse(id)
                : List.of(); // Chưa đăng ký thì không xem nội dung
        model.addAttribute("course", course);
        model.addAttribute("lessons", lessons);
        model.addAttribute("isEnrolled", isEnrolled);
        return "student/courses/detail";
    }

    // ==================== ĐĂNG KÝ KHÓA HỌC ====================

    @PostMapping("/courses/{id}/enroll")
    public String enrollCourse(@PathVariable Long id,
                               @AuthenticationPrincipal UserDetails ud,
                               RedirectAttributes redirectAttr) {
        try {
            enrollmentService.enrollCourse(id, ud.getUsername());
            redirectAttr.addFlashAttribute("successMsg", "Đăng ký khóa học thành công!");
            return "redirect:/student/courses/" + id;
        } catch (IllegalArgumentException e) {
            redirectAttr.addFlashAttribute("errorMsg", e.getMessage());
            return "redirect:/student/courses/" + id;
        }
    }

    @PostMapping("/courses/{id}/cancel")
    public String cancelEnrollment(@PathVariable Long id,
                                   @AuthenticationPrincipal UserDetails ud,
                                   RedirectAttributes redirectAttr) {
        try {
            enrollmentService.cancelEnrollment(id, ud.getUsername());
            redirectAttr.addFlashAttribute("successMsg", "Đã hủy đăng ký khóa học.");
        } catch (Exception e) {
            redirectAttr.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/student/my-courses";
    }

    // ==================== KHÓA HỌC CỦA TÔI ====================

    @GetMapping("/my-courses")
    @Transactional(readOnly = true)
    public String myCourses(@AuthenticationPrincipal UserDetails ud, Model model) {
        List<Enrollment> enrollments = enrollmentService.getStudentEnrollments(ud.getUsername());
        model.addAttribute("enrollments", enrollments);
        return "student/courses/my-courses";
    }

    // ==================== XEM BÀI HỌC ====================

    @GetMapping("/courses/{courseId}/lessons/{lessonId}")
    @Transactional(readOnly = true)
    public String viewLesson(@PathVariable Long courseId,
                             @PathVariable Long lessonId,
                             @AuthenticationPrincipal UserDetails ud,
                             Model model) {
        User student = userService.getUserByUsername(ud.getUsername());
        // Kiểm tra quyền xem (phải đăng ký)
        if (!enrollmentService.isEnrolled(student.getId(), courseId)) {
            return "redirect:/student/courses/" + courseId;
        }
        Course course = courseService.getCourseById(courseId);
        Lesson lesson = lessonService.getLessonById(lessonId);
        List<Lesson> allLessons = lessonService.getLessonsByCourse(courseId);
        int lessonIndex = allLessons.indexOf(lesson);
        model.addAttribute("course", course);
        model.addAttribute("lesson", lesson);
        model.addAttribute("allLessons", allLessons);
        model.addAttribute("lessonIndex", lessonIndex);
        model.addAttribute("videoEmbedUrl", convertToEmbedUrl(lesson.getVideoUrl()));
        return "student/lessons/view";
    }

    // ==================== THÔNG BÁO ====================

    @GetMapping("/courses/{courseId}/notifications")
    @Transactional(readOnly = true)
    public String listNotifications(@PathVariable Long courseId,
                                    @AuthenticationPrincipal UserDetails ud,
                                    Model model) {
        User student = userService.getUserByUsername(ud.getUsername());
        if (!enrollmentService.isEnrolled(student.getId(), courseId)) {
            return "redirect:/student/courses/" + courseId;
        }
        Course course = courseService.getCourseById(courseId);
        List<Notification> notifications = notificationService.getNotificationsByCourse(courseId);
        model.addAttribute("course", course);
        model.addAttribute("notifications", notifications);
        return "student/notifications/list";
    }

    private String convertToEmbedUrl(String url) {
        if (url == null || url.isBlank()) return null;
        if (url.contains("/embed/")) return url;
        try {
            java.net.URI uri = new java.net.URI(url);
            // youtube.com/watch?v=VIDEO_ID
            if (url.contains("youtube.com/watch")) {
                String query = uri.getQuery();
                if (query != null) {
                    for (String pair : query.split("&")) {
                        String[] kv = pair.split("=", 2);
                        if (kv.length == 2 && kv[0].equals("v") && !kv[1].isEmpty()) {
                            return "https://www.youtube.com/embed/" + kv[1];
                        }
                    }
                }
            }
            // youtu.be/VIDEO_ID
            if (url.contains("youtu.be/")) {
                String path = uri.getPath();
                if (path != null && path.length() > 1) {
                    String videoId = path.substring(1).split("[/?#]")[0];
                    if (!videoId.isEmpty()) {
                        return "https://www.youtube.com/embed/" + videoId;
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }
}
