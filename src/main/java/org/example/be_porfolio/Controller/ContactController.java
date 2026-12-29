package org.example.be_porfolio.Controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.be_porfolio.Security.RateLimiter;
import org.example.be_porfolio.DTO.Contact.ContactRequest;
import org.example.be_porfolio.DTO.Contact.ContactResponse;
import org.example.be_porfolio.Service.ContactService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/contacts")
@RequiredArgsConstructor
@Tag(name = "Contacts")
public class ContactController {
    private final ContactService contactService;
    private final RateLimiter rateLimiter;

    @PostMapping // Public API cho khách gửi lời nhắn
    public ResponseEntity<String> sendContact(@Valid @RequestBody ContactRequest req, HttpServletRequest request) {
        rateLimiter.check("contact", request, 5, 60 * 60_000L);
        contactService.saveContact(req);
        return ResponseEntity.ok("Cảm ơn ông, lời nhắn đã được gửi!");
    }

    @GetMapping // API cho Admin check tin nhắn
    public ResponseEntity<List<ContactResponse>> getAll() {
        return ResponseEntity.ok(contactService.getAll());
    }
}
