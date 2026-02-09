#!/usr/bin/env python3
"""
PulseStack Metric Collection Agent

Lightweight process that collects CPU and memory usage metrics from a monitored
service and periodically sends them to the telemetry ingestion service via REST.

Design priorities:
- Low overhead collection (sampling-based)
- Clear, readable code
- Configurable sampling interval
- Graceful error handling
"""

import os
import time
import json
import psutil
import requests
import argparse
import logging
from datetime import datetime, timezone
from typing import Dict, Optional

# Configure logging for agent diagnostics
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)
logger = logging.getLogger(__name__)


class MetricCollector:
    """
    Collects system performance metrics (CPU, memory) for a monitored service.
    
    Responsibilities:
    - Periodically sample CPU and memory usage
    - Timestamp each collection point
    - Batch metrics for efficient transmission
    - Handle collection errors gracefully
    """
    
    def __init__(self, 
                 service_id: str,
                 sampling_interval_seconds: int = 5,
                 batch_size: int = 12):
        """
        Args:
            service_id: Unique identifier for the monitored service
            sampling_interval_seconds: How often to collect metrics (seconds)
            batch_size: How many samples before sending batch (default 12 = 60 sec)
        """
        self.service_id = service_id
        self.sampling_interval = sampling_interval_seconds
        self.batch_size = batch_size
        self.metrics_buffer: list[Dict] = []
        
        logger.info(f"MetricCollector initialized for service: {self.service_id} "
                   f"(interval: {self.sampling_interval}s, batch: {self.batch_size})")
    
    def collect_snapshot(self) -> Dict:
        """
        Capture a single metric snapshot.
        
        Returns:
            Dictionary with timestamp, service_id, cpu_percent, memory_percent
        """
        try:
            # CPU percent over the last sampling interval
            cpu_percent = psutil.cpu_percent(interval=None)
            
            # Process memory usage as percentage of total system memory
            memory_percent = psutil.virtual_memory().percent
            
            snapshot = {
                'timestamp': datetime.now(timezone.utc).isoformat().replace('+00:00', 'Z'),
                'service_id': self.service_id,
                'cpu_percent': round(cpu_percent, 2),
                'memory_percent': round(memory_percent, 2)
            }
            
            return snapshot
        except Exception as e:
            logger.error(f"Error collecting metrics: {e}")
            return None
    
    def buffer_metric(self, metric: Dict) -> bool:
        """
        Add metric to buffer. Flush if batch size reached.
        
        Args:
            metric: Metric snapshot to buffer
            
        Returns:
            True if buffer was flushed, False otherwise
        """
        if metric is None:
            return False
            
        self.metrics_buffer.append(metric)
        
        if len(self.metrics_buffer) >= self.batch_size:
            return True  # Signal to flush
        return False
    
    def get_buffered_metrics(self) -> list[Dict]:
        """Retrieve and clear buffered metrics."""
        metrics = self.metrics_buffer[:]
        self.metrics_buffer.clear()
        return metrics


class TelemetryTransmitter:
    """
    Sends collected metrics to the telemetry ingestion service via REST.
    
    Responsibilities:
    - Format metrics for transmission
    - Handle HTTP communication with retry logic
    - Report transmission status
    """
    
    def __init__(self, ingestion_endpoint: str, max_retries: int = 3):
        """
        Args:
            ingestion_endpoint: URL of telemetry service (e.g., http://localhost:9090)
            max_retries: Number of retry attempts on failure
        """
        self.endpoint = ingestion_endpoint.rstrip('/')
        self.max_retries = max_retries
        self.ingest_url = f"{self.endpoint}/api/metrics/ingest"
        
        logger.info(f"TelemetryTransmitter configured for: {self.ingest_url}")
    
    def transmit(self, metrics: list[Dict]) -> bool:
        """
        Send batch of metrics to telemetry service with retry logic.
        
        Args:
            metrics: List of metric snapshots
            
        Returns:
            True if transmission successful, False otherwise
        """
        if not metrics:
            return True  # Nothing to send
        
        payload = {'metrics': metrics}
        
        for attempt in range(self.max_retries):
            try:
                response = requests.post(
                    self.ingest_url,
                    json=payload,
                    timeout=5
                )
                
                if response.status_code == 200:
                    logger.info(f"Transmitted {len(metrics)} metrics successfully")
                    return True
                else:
                    logger.warning(f"Ingestion returned status {response.status_code}")
                    
            except requests.exceptions.RequestException as e:
                logger.warning(f"Transmission attempt {attempt + 1} failed: {e}")
                
                # Back off before retry
                if attempt < self.max_retries - 1:
                    time.sleep(2 ** attempt)
        
        logger.error(f"Failed to transmit {len(metrics)} metrics after {self.max_retries} attempts")
        return False


def run_agent(service_id: str,
              ingestion_endpoint: str,
              sampling_interval: int = 5,
              batch_size: int = 12,
              duration_seconds: Optional[int] = None):
    """
    Main agent loop: collect metrics and transmit periodically.
    
    Args:
        service_id: Identifier for the monitored service
        ingestion_endpoint: URL of telemetry ingestion service
        sampling_interval: Seconds between metric collections
        batch_size: Number of samples to batch before transmitting
        duration_seconds: Optional test duration (None = run indefinitely)
    """
    collector = MetricCollector(service_id, sampling_interval, batch_size)
    transmitter = TelemetryTransmitter(ingestion_endpoint)
    
    start_time = time.time()
    logger.info(f"Agent started. Service: {service_id}, Endpoint: {ingestion_endpoint}")
    
    try:
        while True:
            # Check if duration limit reached (for testing)
            if duration_seconds and (time.time() - start_time) > duration_seconds:
                logger.info(f"Duration limit ({duration_seconds}s) reached, shutting down")
                
                # Flush any remaining metrics
                remaining = collector.get_buffered_metrics()
                if remaining:
                    transmitter.transmit(remaining)
                break
            
            # Collect metric
            metric = collector.collect_snapshot()
            should_flush = collector.buffer_metric(metric)
            
            # Transmit batch if ready
            if should_flush:
                batch = collector.get_buffered_metrics()
                transmitter.transmit(batch)
            
            # Sleep until next collection
            time.sleep(sampling_interval)
            
    except KeyboardInterrupt:
        logger.info("Agent interrupted by user")
        
        # Flush remaining metrics on shutdown
        remaining = collector.get_buffered_metrics()
        if remaining:
            logger.info("Flushing remaining metrics on shutdown...")
            transmitter.transmit(remaining)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(
        description='PulseStack Metric Collection Agent'
    )
    parser.add_argument('--service-id', 
                       required=True,
                       help='Unique identifier for the monitored service')
    parser.add_argument('--endpoint',
                       default='http://localhost:9090',
                       help='Telemetry ingestion service endpoint (default: http://localhost:9090)')
    parser.add_argument('--interval',
                       type=int,
                       default=5,
                       help='Sampling interval in seconds (default: 5)')
    parser.add_argument('--batch-size',
                       type=int,
                       default=12,
                       help='Metrics per batch before transmission (default: 12 = 60s at 5s interval)')
    parser.add_argument('--duration',
                       type=int,
                       help='Optional test duration in seconds')
    
    args = parser.parse_args()
    
    run_agent(
        service_id=args.service_id,
        ingestion_endpoint=args.endpoint,
        sampling_interval=args.interval,
        batch_size=args.batch_size,
        duration_seconds=args.duration
    )
