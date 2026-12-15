package com.example.demo.controller;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.demo.model.service.CommentService;

@Controller
@RequestMapping("/board/{postId}/comments")
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    // 댓글 작성
    @PostMapping
    public String write(
            @PathVariable("postId") Long postId,
            @RequestParam(name = "content", defaultValue = "") String content,
            Principal principal) {

        if (principal == null) {
            return "redirect:/login";
        }

        try {
            commentService.write(
                    postId,
                    content,
                    principal.getName()
            );

            return "redirect:/board/" + postId + "#comments";

        } catch (IllegalArgumentException e) {

            return "redirect:/board/" + postId
                    + "?commentError#comments";
        }
    }

    // 댓글 삭제
    @PostMapping("/{id}/delete")
    public String delete(
            @PathVariable("postId") Long postId,
            @PathVariable("id") Long id,
            Principal principal) {

        if (principal == null) {
            return "redirect:/login";
        }

        try {
            commentService.delete(id);

            return "redirect:/board/" + postId
                    + "?commentDeleted#comments";

        } catch (IllegalArgumentException e) {

            return "redirect:/board/" + postId
                    + "?commentError#comments";
        }
    }
}