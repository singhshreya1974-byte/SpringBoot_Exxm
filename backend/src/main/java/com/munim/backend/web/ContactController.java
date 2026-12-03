package com.munim.backend.web;

import com.munim.backend.service.ContactService;
import com.munim.backend.service.LedgerService;
import com.munim.backend.web.dto.ContactCreateRequest;
import com.munim.backend.web.dto.ContactResponse;
import com.munim.backend.web.dto.LedgerEntryResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/contacts")
public class ContactController {

    private final ContactService contactService;
    private final LedgerService ledgerService;

    public ContactController(ContactService contactService, LedgerService ledgerService) {
        this.contactService = contactService;
        this.ledgerService = ledgerService;
    }

    @GetMapping
    public List<ContactResponse> list() {
        return contactService.listContacts();
    }

    @GetMapping("/{id}")
    public ContactResponse get(@PathVariable Long id) {
        return contactService.getContact(id);
    }

    @GetMapping("/{id}/ledger")
    public List<LedgerEntryResponse> ledger(@PathVariable Long id) {
        contactService.getContact(id);
        return ledgerService.ledgerForContact(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ContactResponse create(@Valid @RequestBody ContactCreateRequest request) {
        return contactService.createContact(request);
    }
}
