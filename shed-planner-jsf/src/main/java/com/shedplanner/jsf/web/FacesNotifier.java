package com.shedplanner.jsf.web;

public interface FacesNotifier {

  void addError(String summary);

  void addInfo(String summary);

  void clearCookie(String name, String path);
}
