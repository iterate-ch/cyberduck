FROM php:8.4-apache

COPY --from=composer:2 /usr/bin/composer /usr/bin/composer

RUN apt-get update && \
    apt-get install -y --no-install-recommends unzip && \
    rm -rf /var/lib/apt/lists/* && \
    a2enmod rewrite && \
    mkdir -p /data /var/lib/sabredav && \
    chown www-data:www-data /data /var/lib/sabredav

WORKDIR /var/www
RUN composer require --no-interaction --no-progress sabre/dav:^4.7

COPY server.php /var/www/server.php
COPY sabredav.conf /etc/apache2/sites-available/000-default.conf

EXPOSE 80
