package com.example.siperset;

import com.example.siperset.controller.PengajuanController;
import com.example.siperset.service.PengajuanService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
class SipersetApplicationTests {

    @Autowired
    private PengajuanService pengajuanService;

    @Autowired
    private PengajuanController pengajuanController;

    @Test
    @DisplayName("Context loads successfully")
    void contextLoads() {
        assertNotNull(pengajuanService);
        assertNotNull(pengajuanController);
    }
}
