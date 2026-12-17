package com.cargem.crm.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cargem.crm.api.AddressDtos;
import com.cargem.platform.api.error.DomainException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Postcode lookup (ADR-114) against a local stand-in for EasyPostcodes; no network. */
class AddressLookupServiceTest {

  private static final String SAMPLE =
      """
      [{"buildingName":"","buildingNumber":"169","organisationName":"","postCode":"AB10 1AU",
        "postTown":"ABERDEEN","subBuildingName":"Flat 99","thoroughfareAndDescriptor":"Netherkirkgate",
        "county":"ABERDEENSHIRE",
        "envelopeAddress":{"organisation":"","addressLine1":"Flat 99, 169 Netherkirkgate",
          "addressLine2":"","town":"ABERDEEN","county":"ABERDEENSHIRE","postCode":"AB10 1AU",
          "summaryLine":"Flat 99, 169 Netherkirkgate, ABERDEEN, ABERDEENSHIRE, AB10 1AU"}},
       {"buildingNumber":"2","thoroughfareAndDescriptor":"High Street","postTown":"RAINHAM",
        "county":"ESSEX","postCode":"RM13 8AA",
        "envelopeAddress":{"organisation":"Example Motors Ltd","addressLine1":"2 High Street",
          "addressLine2":"","town":"RAINHAM","county":"ESSEX","postCode":"RM13 8AA",
          "summaryLine":"Example Motors Ltd, 2 High Street, RAINHAM, ESSEX, RM13 8AA"}}]
      """;

  private final ObjectMapper json = new ObjectMapper();

  @Test
  @DisplayName("the envelope address fills line 1, town and county, in title case")
  void shapesTheAddress() {
    List<AddressDtos.Address> out = AddressLookupService.parse(SAMPLE, json);
    assertThat(out).hasSize(2);
    AddressDtos.Address flat = out.get(0);
    assertThat(flat.addressLine1()).isEqualTo("Flat 99, 169 Netherkirkgate");
    assertThat(flat.addressLine2()).isNull();
    assertThat(flat.town()).isEqualTo("Aberdeen");
    assertThat(flat.county()).isEqualTo("Aberdeenshire");
    assertThat(flat.postcode()).isEqualTo("AB10 1AU");
    assertThat(flat.label()).startsWith("Flat 99, 169 Netherkirkgate");
    // An organisation takes line 1 and the street moves to line 2.
    assertThat(out.get(1).addressLine1()).isEqualTo("Example Motors Ltd");
    assertThat(out.get(1).addressLine2()).isEqualTo("2 High Street");
  }

  @Test
  @DisplayName("a postcode is tidied, and anything else is refused before any call")
  void validatesThePostcode() {
    assertThat(AddressLookupService.compact(" rm13 8aa ")).isEqualTo("RM138AA");
    assertThatThrownBy(() -> AddressLookupService.compact("not a postcode"))
        .isInstanceOf(DomainException.class);
  }

  @Test
  @DisplayName("without a key the lookup is unavailable")
  void noKeyNoLookup() {
    AddressLookupService service = new AddressLookupService("", "http://127.0.0.1:1", json);
    assertThatThrownBy(() -> service.lookup("RM13 8AA"))
        .isInstanceOf(DomainException.class)
        .hasMessageContaining("not available");
  }

  @Test
  @DisplayName("the key goes once in the Key header, and the compact postcode in the path")
  void sendsTheKeyOnce() throws Exception {
    AtomicReference<List<String>> keys = new AtomicReference<>();
    AtomicReference<String> path = new AtomicReference<>();
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/addresses/",
        ex -> {
          keys.set(ex.getRequestHeaders().get("Key"));
          path.set(ex.getRequestURI().getPath());
          byte[] body = SAMPLE.getBytes(StandardCharsets.UTF_8);
          ex.getResponseHeaders().add("Content-Type", "application/json");
          ex.sendResponseHeaders(200, body.length);
          ex.getResponseBody().write(body);
          ex.close();
        });
    server.start();
    try {
      AddressLookupService service =
          new AddressLookupService(
              "test-key", "http://127.0.0.1:" + server.getAddress().getPort() + "/", json);
      assertThat(service.lookup("ab10 1au")).hasSize(2);
      assertThat(keys.get()).containsExactly("test-key");
      assertThat(path.get()).isEqualTo("/addresses/AB101AU");
    } finally {
      server.stop(0);
    }
  }
}
