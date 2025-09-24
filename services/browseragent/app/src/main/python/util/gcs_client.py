import logging
import os
from pathlib import Path
from typing import Optional

logger = logging.getLogger(__name__)


class GCSClient:
    """Google Cloud Storage client for uploading browser automation assets."""

    def __init__(self, bucket_name: Optional[str] = None):
        """Initialize GCS client with bucket name from environment or parameter."""
        self.bucket_name = bucket_name or os.getenv('BROWSER_AGENT_GCS_BUCKET')
        self._client = None
        self._bucket = None

        if self.bucket_name:
            try:
                from google.cloud import storage
                self._client = storage.Client()
                self._bucket = self._client.bucket(self.bucket_name)
                logger.info(f"GCS client initialized with bucket: {self.bucket_name}")
            except ImportError:
                logger.error("google-cloud-storage library not installed. Cannot use GCS storage.")
                self.bucket_name = None
            except Exception as e:
                logger.error(f"Failed to initialize GCS client: {e}")
                self.bucket_name = None

    def is_available(self) -> bool:
        """Check if GCS client is properly configured and available."""
        return self.bucket_name is not None and self._client is not None and self._bucket is not None

    def upload_file(self, file_path: Path, gcs_path: str, content_type: str = None) -> Optional[str]:
        """
        Upload a file to GCS bucket.

        Args:
            file_path: Local file path to upload
            gcs_path: Destination path in GCS bucket (e.g., "session_id/run_id/filename.png")
            content_type: MIME type of the file (auto-detected if None)

        Returns:
            Public URL of uploaded file or None if upload failed
        """
        if not self.is_available():
            logger.warning("GCS client not available for upload")
            return None

        if not file_path.exists():
            logger.error(f"File does not exist: {file_path}")
            return None

        try:
            blob = self._bucket.blob(gcs_path)

            # Auto-detect content type if not provided
            if content_type is None:
                if file_path.suffix.lower() == '.png':
                    content_type = 'image/png'
                elif file_path.suffix.lower() == '.gif':
                    content_type = 'image/gif'
                elif file_path.suffix.lower() in ['.jpg', '.jpeg']:
                    content_type = 'image/jpeg'
                elif file_path.suffix.lower() == '.mp4':
                    content_type = 'video/mp4'
                elif file_path.suffix.lower() == '.webm':
                    content_type = 'video/webm'
                elif file_path.suffix.lower() == '.avi':
                    content_type = 'video/avi'
                else:
                    content_type = 'application/octet-stream'

            # Upload file
            blob.upload_from_filename(str(file_path), content_type=content_type)

            # Return full GCS URL for signed URL generation downstream
            gcs_url = f"gs://{self.bucket_name}/{gcs_path}"
            logger.info(f"Successfully uploaded {file_path} to GCS: {gcs_url}")
            return gcs_url

        except Exception as e:
            logger.error(f"Failed to upload {file_path} to GCS: {e}")
            return None

    def upload_bytes(self, data: bytes, gcs_path: str, content_type: str = 'application/octet-stream') -> Optional[str]:
        """
        Upload bytes data directly to GCS bucket.

        Args:
            data: Bytes data to upload
            gcs_path: Destination path in GCS bucket (e.g., "session_id/run_id/filename.png")
            content_type: MIME type of the data

        Returns:
            Public URL of uploaded file or None if upload failed
        """
        if not self.is_available():
            logger.warning("GCS client not available for upload")
            return None

        try:
            blob = self._bucket.blob(gcs_path)

            # Upload bytes data
            blob.upload_from_string(data, content_type=content_type)

            # Return full GCS URL for signed URL generation downstream
            gcs_url = f"gs://{self.bucket_name}/{gcs_path}"
            logger.info(f"Successfully uploaded bytes data to GCS: {gcs_url}")
            return gcs_url

        except Exception as e:
            logger.error(f"Failed to upload bytes data to GCS: {e}")
            return None

    def upload_directory_files(self, local_dir: Path, gcs_base_path: str, file_patterns: list[str] = None, delete_after_upload: bool = True) -> list[str]:
        """
        Upload multiple files from a directory to GCS.

        Args:
            local_dir: Local directory containing files to upload
            gcs_base_path: Base GCS path (e.g., "assets/session_id/recordings")
            file_patterns: List of glob patterns to match files (e.g., ["*.mp4", "*.webm"])
            delete_after_upload: Whether to delete local files after successful upload

        Returns:
            List of GCS URLs for successfully uploaded files
        """
        if not self.is_available():
            logger.warning("GCS client not available for directory upload")
            return []

        if not local_dir.exists():
            logger.warning(f"Local directory does not exist: {local_dir}")
            return []

        # Default file patterns if none provided
        if file_patterns is None:
            file_patterns = ["*"]

        # Find all matching files
        files_to_upload = []
        for pattern in file_patterns:
            files_to_upload.extend(local_dir.glob(pattern))

        if not files_to_upload:
            logger.info(f"No files found matching patterns {file_patterns} in {local_dir}")
            return []

        logger.info(f"Found {len(files_to_upload)} files to upload from {local_dir}")

        uploaded_urls = []
        for file_path in sorted(files_to_upload):
            try:
                # Create GCS path: base_path + filename
                gcs_path = f"{gcs_base_path}/{file_path.name}"

                # Upload file to GCS
                gcs_url = self.upload_file(file_path, gcs_path)

                if gcs_url:
                    uploaded_urls.append(gcs_url)
                    logger.info(f"Successfully uploaded file to GCS: {gcs_url}")

                    # Delete local file after successful upload if requested
                    if delete_after_upload:
                        try:
                            file_path.unlink()
                            logger.info(f"Deleted local file: {file_path}")
                        except Exception as delete_error:
                            logger.warning(f"Failed to delete local file {file_path}: {delete_error}")
                else:
                    logger.error(f"Failed to upload file {file_path} to GCS")

            except Exception as e:
                logger.error(f"Error processing file {file_path}: {e}")

        logger.info(f"Successfully uploaded {len(uploaded_urls)} out of {len(files_to_upload)} files")
        return uploaded_urls

    def get_public_url(self, gcs_path: str) -> str:
        """
        Get the public URL for a GCS object.

        Args:
            gcs_path: Path in GCS bucket

        Returns:
            Public URL string
        """
        if not self.is_available():
            return f"gs://{self.bucket_name or 'unknown'}/{gcs_path}"

        blob = self._bucket.blob(gcs_path)
        return blob.public_url