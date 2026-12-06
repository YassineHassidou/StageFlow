package com.stageflow.service;

import java.nio.file.Path;

public record CvDownload(Path path, String originalFileName, String contentType) { }
