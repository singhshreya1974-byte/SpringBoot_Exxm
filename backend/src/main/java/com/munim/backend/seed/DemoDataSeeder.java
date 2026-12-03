package com.munim.backend.seed;

import com.munim.backend.domain.Contact;
import com.munim.backend.repository.ContactRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final ContactRepository contactRepository;

    public DemoDataSeeder(ContactRepository contactRepository) {
        this.contactRepository = contactRepository;
    }

    @Override
    public void run(String... args) {
        if (contactRepository.count() > 0) {
            return;
        }

        List<Contact> contacts = List.of(
                new Contact("Ramesh Kumar", "919876543210", "ramesh,ramesh kumar"),
                new Contact("Ramesh Gupta", "919876543211", "ramesh,ramesh gupta"),
                new Contact("Sharma Ji", "919876543212", "sharma,suresh sharma"),
                new Contact("Priya Devi", "919876543213", "priya,priya devi")
        );
        contactRepository.saveAll(contacts);
        log.info("Seeded {} demo contacts", contacts.size());
    }
}
