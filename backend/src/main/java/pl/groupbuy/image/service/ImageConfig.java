package pl.groupbuy.image.service;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ImageProperties.class)
public class ImageConfig {

    @Bean
    public ImageProcessor imageProcessor(ImageProperties properties) {
        return new ImageProcessor(properties.maxPixels());
    }
}
