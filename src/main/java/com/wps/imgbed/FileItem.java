package com.wps.imgbed;

public record FileItem(String id, String name, long size, boolean dir, double mtime) {}