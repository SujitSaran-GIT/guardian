package com.guardian.service;

import com.maxmind.geoip2.DatabaseReader;
import com.maxmind.geoip2.exception.GeoIp2Exception;
import com.maxmind.geoip2.model.CityResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import jakarta.annotation.PostConstruct;
import java.io.File;
import java.io.IOException;
import java.net.InetAddress;

@Service
@Slf4j
public class GeoIpService {
    
    @Value("${geoip.database-path}")
    private String databasePath;
    
    private DatabaseReader reader;
    
    @PostConstruct
    public void init() {
        try {
            File database = new File(databasePath);
            if (database.exists()) {
                reader = new DatabaseReader.Builder(database).build();
                log.info("GeoIP database loaded successfully");
            } else {
                log.warn("GeoIP database not found at: {}", databasePath);
            }
        } catch (IOException e) {
            log.error("Failed to load GeoIP database: {}", e.getMessage());
        }
    }
    
    public String getLocation(String ipAddress) {
        if (reader == null) {
            return "Unknown";
        }
        
        try {
            InetAddress inetAddress = InetAddress.getByName(ipAddress);
            CityResponse response = reader.city(inetAddress);
            
            String city = response.getCity().getName();
            String country = response.getCountry().getName();
            
            if (city != null && country != null) {
                return city + ", " + country;
            } else if (country != null) {
                return country;
            }
            return "Unknown";
        } catch (IOException | GeoIp2Exception e) {
            log.warn("Failed to get location for IP {}: {}", ipAddress, e.getMessage());
            return "Unknown";
        }
    }
    
    public String getCountryCode(String ipAddress) {
        if (reader == null) {
            return "XX";
        }
        
        try {
            InetAddress inetAddress = InetAddress.getByName(ipAddress);
            CityResponse response = reader.city(inetAddress);
            return response.getCountry().getIsoCode();
        } catch (IOException | GeoIp2Exception e) {
            log.warn("Failed to get country code for IP {}: {}", ipAddress, e.getMessage());
            return "XX";
        }
    }
}
