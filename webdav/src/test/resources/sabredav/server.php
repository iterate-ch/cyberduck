<?php

require __DIR__ . '/vendor/autoload.php';

use Sabre\DAV;

$pdo = new PDO('sqlite:/var/lib/sabredav/db.sqlite');
$pdo->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
$pdo->exec('CREATE TABLE IF NOT EXISTS propertystorage (id INTEGER PRIMARY KEY ASC NOT NULL, path TEXT NOT NULL, name TEXT NOT NULL, valuetype INTEGER NOT NULL, value BLOB)');
$pdo->exec('CREATE UNIQUE INDEX IF NOT EXISTS path_property ON propertystorage (path, name)');

$server = new DAV\Server(new DAV\FSExt\Directory('/data'));
$server->setBaseUri('/');
$server->addPlugin(new DAV\Auth\Plugin(new DAV\Auth\Backend\BasicCallBack(function ($username, $password) {
    return $username === 'cyberduck' && $password === 'cyberduck';
})));
$server->addPlugin(new DAV\Locks\Plugin(new DAV\Locks\Backend\File('/var/lib/sabredav/locks')));
$server->addPlugin(new DAV\PropertyStorage\Plugin(new DAV\PropertyStorage\Backend\PDO($pdo)));
// PATCH with X-Update-Range
$server->addPlugin(new DAV\PartialUpdate\Plugin());
$server->start();
