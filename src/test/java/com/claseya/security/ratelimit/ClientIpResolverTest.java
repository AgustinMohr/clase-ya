package com.claseya.security.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class ClientIpResolverTest {

    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @Test
    void resolve_usesRemoteAddressWhenForwardedHeadersAreNotTrusted() {
        RateLimitProperties properties = new RateLimitProperties();
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "203.0.113.7");

        assertThat(new ClientIpResolver(properties).resolve(request)).isEqualTo("10.0.0.1");
    }

    @Test
    void resolve_usesFirstXForwardedForValueWhenTrusted() {
        RateLimitProperties properties = new RateLimitProperties();
        properties.setTrustForwardedHeaders(true);
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "203.0.113.7, 10.0.0.1");

        assertThat(new ClientIpResolver(properties).resolve(request)).isEqualTo("203.0.113.7");
    }

    @Test
    void resolve_stripsPortFromForwardedIpv4() {
        RateLimitProperties properties = new RateLimitProperties();
        properties.setTrustForwardedHeaders(true);
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "203.0.113.7:5555");

        assertThat(new ClientIpResolver(properties).resolve(request)).isEqualTo("203.0.113.7");
    }

    @Test
    void resolve_parsesIpv6FromXForwardedFor() {
        RateLimitProperties properties = new RateLimitProperties();
        properties.setTrustForwardedHeaders(true);
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "[2001:db8::1]:1234, 10.0.0.1");

        assertThat(new ClientIpResolver(properties).resolve(request)).isEqualTo("2001:db8::1");
    }

    /**
     * CR-01: Vercel overwrites X-Forwarded-For but passes a client-supplied Forwarded header
     * through, so a spoofed Forwarded value must never pick the rate-limit bucket.
     */
    @Test
    void resolve_ignoresSpoofedForwardedHeaderAndUsesXForwardedFor() {
        RateLimitProperties properties = new RateLimitProperties();
        properties.setTrustForwardedHeaders(true);
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("Forwarded", "for=198.51.100.9;proto=https");
        request.addHeader("X-Forwarded-For", "203.0.113.7, 10.0.0.1");

        assertThat(new ClientIpResolver(properties).resolve(request)).isEqualTo("203.0.113.7");
    }

    @Test
    void resolve_ignoresForwardedHeaderWithoutXForwardedFor() {
        RateLimitProperties properties = new RateLimitProperties();
        properties.setTrustForwardedHeaders(true);
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("Forwarded", "for=198.51.100.9");

        assertThat(new ClientIpResolver(properties).resolve(request)).isEqualTo("10.0.0.1");
    }

    @Test
    void resolve_fallsBackToRemoteAddressWhenTheHeaderIsInvalid() {
        RateLimitProperties properties = new RateLimitProperties();
        properties.setTrustForwardedHeaders(true);
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "not-an-ip");

        assertThat(new ClientIpResolver(properties).resolve(request)).isEqualTo("10.0.0.1");
    }
}
