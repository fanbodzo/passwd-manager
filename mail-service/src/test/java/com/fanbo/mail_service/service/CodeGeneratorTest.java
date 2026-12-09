package com.fanbo.mail_service.service;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CodeGeneratorTest {

    private final CodeGenerator codeGenerator = new CodeGenerator();

    @Test
    void generateCode_shouldReturnSixDigits() {
        for (int i = 0; i < 1000; i++) {
            assertThat(codeGenerator.generateCode()).matches("\\d{6}");
        }
    }

    @Test
    void generateCode_shouldNotRepeatTheSameCode() {
        //1000 kodow z miliona mozliwych - praktycznie wszystkie powinny byc rozne
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            codes.add(codeGenerator.generateCode());
        }
        assertThat(codes).hasSizeGreaterThan(990);
    }
}
