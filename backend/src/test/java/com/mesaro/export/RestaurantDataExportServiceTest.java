package com.mesaro.export;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RestaurantDataExportServiceTest {

    @Test
    void csvCellQuotesSpecialCharactersAndNeutralizesFormulas() {
        assertThat(RestaurantDataExportService.csvCell(null)).isEmpty();
        assertThat(RestaurantDataExportService.csvCell("Ada")).isEqualTo("Ada");
        assertThat(RestaurantDataExportService.csvCell("Smith, Ada")).isEqualTo("\"Smith, Ada\"");
        assertThat(RestaurantDataExportService.csvCell("say \"hi\"")).isEqualTo("\"say \"\"hi\"\"\"");
        assertThat(RestaurantDataExportService.csvCell("=HYPERLINK")).isEqualTo("'=HYPERLINK");
    }
}
