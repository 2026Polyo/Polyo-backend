package com.polyo.polyo.blockunlock;

import java.util.List;

public record BlockUnlocksResponse(List<String> base, List<String> special) {
}
