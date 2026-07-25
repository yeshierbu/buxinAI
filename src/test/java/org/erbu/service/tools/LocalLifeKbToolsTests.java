package org.erbu.service.tools;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalLifeKbToolsTests {

    private final LocalLifeKbTools tools = new LocalLifeKbTools();

    @Test
    void findsChineseParaphraseByBigrams() {
        String result = tools.searchKnowledge("优惠券怎么用");

        assertTrue(result.startsWith("FOUND"));
        assertTrue(result.contains("优惠券如何使用"));
    }

    @Test
    void onlyShowsMerchantHotlineToMerchants() {
        assertFalse(tools.getContact("user").contains("商家专线"));
        assertTrue(tools.getContact("merchant").contains("商家专线"));
    }
}
