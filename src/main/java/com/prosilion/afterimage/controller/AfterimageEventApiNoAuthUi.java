package com.prosilion.afterimage.controller;

import com.prosilion.superconductor.autoconfigure.base.web.event.EventApiNoAuthUiIF;

public class AfterimageEventApiNoAuthUi implements EventApiNoAuthUiIF {
  @Override
  public String getEventNoAuthHtmlFile() {
    return "thymeleaf/badge-definition-reputation-event";
  }
}
