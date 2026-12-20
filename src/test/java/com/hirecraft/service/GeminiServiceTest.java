package com.hirecraft.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirecraft.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GeminiServiceTest {
    @Test
    void retriesOnceAfterTransientGeminiServerError() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        String response = """
                {"candidates":[{"content":{"parts":[{"text":"{\\"questions\\":[\\"How do you design a reliable service?\\",\\"How do you test a data layer?\\",\\"How do you debug production issues?\\"]}"}]}}]}
                """;
        server.expect(requestTo(org.hamcrest.Matchers.containsString("generateContent")))
                .andRespond(withServerError());
        server.expect(requestTo(org.hamcrest.Matchers.containsString("generateContent")))
                .andRespond(withSuccess(response, MediaType.APPLICATION_JSON));
        GeminiService service = new GeminiService(builder.build(), new ObjectMapper(), "test-key", "gemini-3.6-flash");

        var result = service.generateQuestions("Java Developer", "Fresher", "Technical", "Medium");

        assertThat(result.questions()).hasSize(3);
        server.verify();
    }

    @Test
    void reportsGeminiRateLimitsWithoutRetrying() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("generateContent")))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        GeminiService service = new GeminiService(builder.build(), new ObjectMapper(), "test-key", "gemini-3.6-flash");

        assertThatThrownBy(() -> service.generateQuestions("Java Developer", "Fresher", "Technical", "Medium"))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.status()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS));
        server.verify();
    }

    @Test
    void sendsPromptToGeminiAndParsesStructuredQuestions() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/models/gemini-3.6-flash:generateContent")))
                .andExpect(header("x-goog-api-key", "test-key"))
                .andRespond(withSuccess("""
                        {"candidates":[{"content":{"parts":[{"text":"{\\"questions\\":[\\"How do you design a reliable service?\\",\\"How do you test a data layer?\\",\\"How do you debug production issues?\\"]}"}]}}]}
                        """, MediaType.APPLICATION_JSON));
        GeminiService service = new GeminiService(builder.build(), new ObjectMapper(), "test-key", "gemini-3.6-flash");

        var result = service.generateQuestions("Java Developer", "Fresher", "Technical", "Medium");

        assertThat(result.questions()).hasSize(3);
        assertThat(result.questions().getFirst()).contains("reliable service");
        server.verify();
    }

    @Test
    void refusesToCallGeminiWithoutServerApiKey() {
        GeminiService service = new GeminiService(RestClient.builder().build(), new ObjectMapper(), "", "gemini-3.6-flash");

        assertThatThrownBy(() -> service.generateQuestions("Java Developer", "Fresher", "Technical", "Medium"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("GEMINI_API_KEY");
    }

    @Test
    void rejectsPlaceholderApiKeyWithoutCallingGemini() {
        GeminiService service = new GeminiService(RestClient.builder().build(), new ObjectMapper(), "your-gemini-api-key", "gemini-3.6-flash");

        assertThatThrownBy(() -> service.generateQuestions("Java Developer", "Fresher", "Technical", "Medium"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("placeholder");
    }

    @Test
    void reportsInvalidApiKeyClearly() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("generateContent")))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"error":{"status":"INVALID_ARGUMENT","message":"API key not valid. Please pass a valid API key."}}
                                """));
        GeminiService service = new GeminiService(builder.build(), new ObjectMapper(), "bad-key", "gemini-3.6-flash");

        assertThatThrownBy(() -> service.generateQuestions("Java Developer", "Fresher", "Technical", "Medium"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("GEMINI_API_KEY is invalid");
        server.verify();
    }

    @Test
    void reportsMissingModelClearly() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("generateContent")))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"error":{"status":"NOT_FOUND","message":"Model not found."}}
                                """));
        GeminiService service = new GeminiService(builder.build(), new ObjectMapper(), "test-key", "unknown-model");

        assertThatThrownBy(() -> service.generateQuestions("Java Developer", "Fresher", "Technical", "Medium"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("unknown-model");
        server.verify();
    }

    @Test
    void transcribesRecordedAudioViaGemini() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("generateContent")))
                .andRespond(withSuccess("""
                        {"candidates":[{"content":{"parts":[{"text":"{\\"transcript\\":\\"A process has its own memory space while threads share memory.\\"}"}]}}]}
                        """, MediaType.APPLICATION_JSON));
        GeminiService service = new GeminiService(builder.build(), new ObjectMapper(), "test-key", "gemini-3.5-flash-lite");

        var result = service.transcribeAudio(new byte[] {1, 2, 3, 4}, "audio/webm;codecs=opus");

        assertThat(result.transcript()).contains("memory space");
        server.verify();
    }

    @Test
    void rejectsQuestionSetsThatAreTooShort() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("generateContent")))
                .andRespond(withSuccess("""
                        {"candidates":[{"content":{"parts":[{"text":"{\\"questions\\":[\\"Only one question\\"]}"}]}}]}
                        """, MediaType.APPLICATION_JSON));
        GeminiService service = new GeminiService(builder.build(), new ObjectMapper(), "test-key", "gemini-3.6-flash");

        assertThatThrownBy(() -> service.generateQuestions("Java Developer", "Fresher", "Technical", "Easy"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("invalid response");
        server.verify();
    }
}
