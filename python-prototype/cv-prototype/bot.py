import time
import random

class PushupBot:
    def __init__(self):
        self.counter = 0
        self.last_time = time.time()
        self.interval = 1.2  # First pushup happens after 1.2s
        
    def update(self, current_time):
        """Called every frame to check if the bot should score."""
        if current_time - self.last_time > self.interval:
            self.counter += 1
            self.last_time = current_time
            # Simulate fatigue
            self.interval += random.uniform(0.05, 0.65)