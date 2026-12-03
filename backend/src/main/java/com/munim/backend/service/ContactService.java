package com.munim.backend.service;

import com.munim.backend.domain.Contact;
import com.munim.backend.exception.ApiException;
import com.munim.backend.parser.TextNormalizer;
import com.munim.backend.repository.ContactRepository;
import com.munim.backend.web.dto.ContactCreateRequest;
import com.munim.backend.web.dto.ContactResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ContactService {

    private final ContactRepository contactRepository;
    private final LedgerService ledgerService;

    public ContactService(ContactRepository contactRepository, LedgerService ledgerService) {
        this.contactRepository = contactRepository;
        this.ledgerService = ledgerService;
    }

    @Transactional(readOnly = true)
    public List<ContactResponse> listContacts() {
        return contactRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ContactResponse getContact(Long contactId) {
        Contact contact = contactRepository.findById(contactId)
                .orElseThrow(() -> ApiException.notFound("Contact not found: " + contactId));
        return toResponse(contact);
    }

    @Transactional
    public ContactResponse createContact(ContactCreateRequest request) {
        String name = request.name() == null ? "" : request.name().trim();
        String phone = TextNormalizer.normalizePhone(request.phone());
        if (name.isBlank()) {
            throw ApiException.badRequest("Contact name is required");
        }
        if (phone.isBlank()) {
            throw ApiException.badRequest("Contact phone is required");
        }
        if (contactRepository.findByPhone(phone).isPresent()) {
            throw ApiException.conflict("A contact with this phone already exists");
        }

        String aliases = request.aliases() == null
                ? null
                : request.aliases().stream()
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .reduce((left, right) -> left + "," + right)
                .orElse(null);

        Contact contact = new Contact(name, phone, aliases);
        Contact saved = contactRepository.save(contact);
        return toResponse(saved);
    }

    public ContactResponse toResponse(Contact contact) {
        return new ContactResponse(
                contact.getId(),
                contact.getName(),
                contact.getPhone(),
                contact.aliasList(),
                contact.isActive(),
                ledgerService.balance(contact.getId()),
                contact.getCreatedAt()
        );
    }
}
