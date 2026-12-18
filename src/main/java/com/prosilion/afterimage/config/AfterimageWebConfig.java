package com.prosilion.afterimage.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.ComponentScan;

@AutoConfiguration
@ComponentScan(
   basePackageClasses = com.prosilion.afterimage.controller.AfterimageNostrEventController.class
//   ,
//    basePackages = {
////        "com.prosilion.superconductor.base.plugin.filter"
//        "com.prosilion.superconductor.base.service.request.plugin.filter"
//   }
)
public class AfterimageWebConfig {
}
