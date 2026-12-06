package com.biolab.ticketing.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ws.wsdl.wsdl11.DefaultWsdl11Definition;
import org.springframework.xml.xsd.SimpleXsdSchema;
import org.springframework.xml.xsd.XsdSchema;

@Configuration(proxyBeanMethods = false)
public class WebServiceConfig {

    public static final String NAMESPACE = "http://biolab.maxima/ticketing";

    @Bean
    public XsdSchema ticketingSchema() {
        return new SimpleXsdSchema(new ClassPathResource("META-INF/schemas/ticketing.xsd"));
    }

    // The bean name decides the URL: http://localhost:8082/services/ticketing.wsdl
    @Bean(name = "ticketing")
    public DefaultWsdl11Definition ticketingWsdl(XsdSchema ticketingSchema) {
        DefaultWsdl11Definition wsdl = new DefaultWsdl11Definition();
        wsdl.setPortTypeName("TicketingPort");
        wsdl.setLocationUri("/services");
        wsdl.setTargetNamespace(NAMESPACE);
        wsdl.setSchema(ticketingSchema);
        return wsdl;
    }

    // Injected so the time can be controlled in tests
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
