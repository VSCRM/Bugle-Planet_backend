package net.bugleplanet.backend.dto;

// What the frontend's UploadedImageSchema expects: the id (a string) to put into a profile or an article, and the address to show a preview from
public record UploadedImageResponse(String id, String url) {}
