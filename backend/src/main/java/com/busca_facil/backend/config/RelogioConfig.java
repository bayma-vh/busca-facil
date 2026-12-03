package com.busca_facil.backend.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// @Configuration: classe que DECLARA beans manualmente.
// @Bean: o objeto devolvido pelo método passa a ser gerenciado pelo Spring e pode ser
// injetado em qualquer construtor que peça um Clock (como o do OfertaService).
// Precisamos disso porque Clock é uma classe do Java, e não uma classe nossa com @Service.
@Configuration
public class RelogioConfig {

    @Bean
    public Clock relogio() {
        return Clock.systemDefaultZone(); // relógio real, no fuso horário do sistema
    }
}
