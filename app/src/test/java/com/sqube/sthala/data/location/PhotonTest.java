package com.sqube.sthala.data.location;

import org.junit.Test;
import static org.junit.Assert.*;

public class PhotonTest {
    private String label(String properties) {
        return Photon.parse("{\"features\":[{\"properties\":{" + properties + "}}]}");
    }

    @Test public void formatsStreetAndRemovesDuplicates() {
        assertEquals("12 Main Road, Bengaluru, India", label(
            "\"street\":\"Main Road\",\"housenumber\":\"12\",\"city\":\"Bengaluru\","
            + "\"county\":\"Bengaluru\",\"country\":\"India\",\"postcode\":null"));
    }

    @Test public void missingOrMalformedResultsLeaveCoordinatesAlone() {
        assertNull(Photon.parse("not JSON"));
        assertNull(Photon.parse("{\"features\":[]}"));
        assertNull(label(""));
        assertNull(label("\"type\":\"house\",\"name\":\"Nearby company\""));
    }

    @Test public void validatesCoordinatesBeforeNetworking() throws Exception {
        assertNull(Photon.reverse(Double.NaN, 77));
        assertNull(Photon.reverse(12, 181));
    }
}
