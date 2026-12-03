package com.munim.backend.parser;

import com.munim.backend.domain.Contact;

import java.util.List;

public interface IntentParser {

    ParsedIntent parse(String text, List<Contact> contacts);
}
