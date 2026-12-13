package pl.engineering.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class NbpRateClientTest {
    private NbpRateClient client;
    private MockRestServiceServer server;

    @BeforeEach
    void setup() {
        client = new NbpRateClient(new RestTemplateBuilder().additionalCustomizers(
                template -> server = MockRestServiceServer.bindTo(template).build()));
    }

    @Test
    void readsAllSupportedForeignRatesFromOneTable() {
        server.expect(requestTo(NbpRateClient.URL)).andRespond(withSuccess("""
                [{"table":"A","no":"001/A/NBP/2024","effectiveDate":"2024-01-02","rates":[
                {"currency":"euro","code":"EUR","mid":4.3000},{"code":"USD","mid":4.0123},
                {"code":"GBP","mid":5.2001},{"code":"CHF","mid":4.5004}]}]
                """, MediaType.APPLICATION_JSON));
        var table = client.fetch();
        assertThat(table.number()).isEqualTo("001/A/NBP/2024");
        assertThat(table.eurPln()).isEqualByComparingTo("4.30");
        assertThat(table.usdPln()).isEqualByComparingTo("4.0123");
        assertThat(table.gbpPln()).isEqualByComparingTo("5.2001");
        assertThat(table.chfPln()).isEqualByComparingTo("4.5004");
        server.verify();
    }

    @Test
    void rejectsIncompleteTableRatherThanMixingDates() {
        server.expect(requestTo(NbpRateClient.URL)).andRespond(withSuccess("""
                [{"table":"A","no":"001/A/NBP/2024","effectiveDate":"2024-01-02","rates":[
                {"code":"EUR","mid":4.30},{"code":"USD","mid":4.00},{"code":"GBP","mid":5.20}]}]
                """, MediaType.APPLICATION_JSON));
        assertThatThrownBy(client::fetch).isInstanceOf(IllegalStateException.class);
    }
}
